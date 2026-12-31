package ru.converter.service;

import com.google.gson.JsonArray; //импорт типа JSON-массива
import com.google.gson.JsonElement; //импорт базового JSON-элемента
import com.google.gson.JsonObject; //импорт типа JSON-объекта
import com.google.gson.JsonParseException; //импорт исключения разбора JSON
import com.google.gson.JsonParser; //импорт парсера JSON-строк
import ru.converter.exception.ApiRequestException; //импорт собственного исключения API
import ru.converter.model.Asset; //импорт модели валюты

import java.io.IOException; //импорт исключения ввода-вывода для HTTP
import java.net.URI; //импорт класса адреса URI
import java.net.http.HttpClient; //импорт встроенного HTTP-клиента Java
import java.net.http.HttpRequest; //импорт класса HTTP-запроса
import java.net.http.HttpResponse; //импорт класса HTTP-ответа
import java.time.Duration; //импорт класса длительности для таймаутов
import java.time.Instant; //импорт момента времени для меток CoinGecko
import java.time.LocalDate; //импорт даты без времени для Frankfurter API
import java.time.ZoneId; //импорт часового пояса системы
import java.time.format.DateTimeFormatter; //импорт форматтера дат
import java.util.LinkedHashMap; //импорт карты сохраняющей порядок вставки
import java.util.Locale; //импорт локали для безопасного нижнего регистра
import java.util.Map; //импорт интерфейса словаря Map
import java.util.TreeMap; //импорт сортирующей карты для хронологии дат

public class RateService { //сервис получения текущих и исторических курсов из сети
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd"); //формат даты для ключей графика и API
    private final HttpClient httpClient; //переиспользуемый HTTP-клиент для всех запросов

    public RateService() { //конструктор сервиса курсов
        this.httpClient = HttpClient.newBuilder() //создаёт строитель HTTP-клиента
                .connectTimeout(Duration.ofSeconds(10)) //задаёт таймаут подключения 10 секунд
                .build(); //собирает готовый HttpClient
    }

    public double getRate(Asset from, Asset to) throws ApiRequestException { //получает текущий курс одной единицы from в to
        if (from.getCode().equals(to.getCode())) { //если выбрана одна и та же валюта
            return 1.0; //курс сам к себе всегда равен единице
        }
        if (!from.isCrypto() && !to.isCrypto()) { //если обе валюты фиатные
            return fetchFiatRate(from.getCode(), to.getCode()); //запрашивает курс через ExchangeRate-API
        }
        if (from.isCrypto() && !to.isCrypto()) { //если переводим из крипты в фиат
            return fetchCryptoPrice(from.getApiId(), to.getCode().toLowerCase(Locale.ROOT)); //запрашивает цену монеты в фиате через CoinGecko
        }
        if (!from.isCrypto() && to.isCrypto()) { //если переводим из фиата в крипту
            double cryptoInFiat = fetchCryptoPrice(to.getApiId(), from.getCode().toLowerCase(Locale.ROOT)); //получает цену монеты в исходном фиате
            return 1.0 / cryptoInFiat; //переворачивает курс для получения обратной пары
        }
        return fetchCryptoToCryptoRate(from.getApiId(), to.getApiId()); //если обе валюты крипто, считает кросс-курс через USD
    }

    public Map<String, Double> getHistory(Asset from, Asset to, int days) throws ApiRequestException { //получает историю курсов по дням для графика
        if (from.getCode().equals(to.getCode())) { //нельзя построить информативный график для одной и той же валюты
            throw new ApiRequestException("Выберите две разные валюты для построения графика."); //выбрасывает исключение с понятным текстом
        }
        if (!from.isCrypto() && !to.isCrypto()) { //ветка истории для двух фиатных валют
            return fetchFiatHistory(from.getCode(), to.getCode(), days); //запрашивает историю через Frankfurter API
        }
        if (from.isCrypto() && !to.isCrypto()) { //ветка истории крипта -> фиат
            return fetchCryptoHistory(from.getApiId(), to.getCode().toLowerCase(Locale.ROOT), days); //получает график монеты в целевом фиате
        }
        if (!from.isCrypto() && to.isCrypto()) { //ветка истории фиат -> крипта
            Map<String, Double> raw = fetchCryptoHistory(to.getApiId(), from.getCode().toLowerCase(Locale.ROOT), days); //получает обратный график из CoinGecko
            Map<String, Double> inverted = new LinkedHashMap<>(); //новая карта для перевёрнутых значений
            for (Map.Entry<String, Double> entry : raw.entrySet()) { //обходит каждую точку по дате
                if (entry.getValue() > 0) { //защита от деления на ноль
                    inverted.put(entry.getKey(), 1.0 / entry.getValue()); //сохраняет обратный курс для этой даты
                }
            }
            return inverted; //возвращает перевёрнутую историю
        }
        Map<String, Double> fromUsd = fetchCryptoHistory(from.getApiId(), "usd", days); //загружает историю первой монеты в USD
        Map<String, Double> toUsd = fetchCryptoHistory(to.getApiId(), "usd", days); //загружает историю второй монеты в USD
        Map<String, Double> cross = new LinkedHashMap<>(); //карта для кросс-курса по общим датам
        for (Map.Entry<String, Double> entry : fromUsd.entrySet()) { //обходит даты первой монеты
            Double secondPrice = toUsd.get(entry.getKey()); //ищет цену второй монеты на ту же дату
            if (secondPrice != null && secondPrice > 0) { //проверяет что цена найдена и положительна
                cross.put(entry.getKey(), entry.getValue() / secondPrice); //вычисляет отношение двух цен
            }
        }
        if (cross.isEmpty()) { //если общих дат не нашлось
            throw new ApiRequestException("Не удалось совместить даты для выбранной криптопары."); //выбрасывает исключение API
        }
        return cross; //возвращает итоговую историю кросс-курса
    }

    private double fetchFiatRate(String fromCode, String toCode) throws ApiRequestException { //запрашивает курс фиатной пары с open.er-api.com
        String url = "https://open.er-api.com/v6/latest/" + fromCode; //формирует адрес запроса по базовой валюте
        String body = sendGet(url); //выполняет GET-запрос и получает тело ответа
        try { //блок безопасного разбора JSON
            JsonObject root = JsonParser.parseString(body).getAsJsonObject(); //парсит JSON в корневой объект
            if (!root.has("result") || !"success".equals(root.get("result").getAsString())) { //проверяет статус успеха от API
                throw new ApiRequestException("Сервис валют вернул ошибку для базы " + fromCode); //сообщает о некорректном ответе
            }
            JsonObject rates = root.getAsJsonObject("rates"); //достаёт вложенный объект со всеми курсами
            if (rates == null || !rates.has(toCode)) { //проверяет наличие нужной целевой валюты
                throw new ApiRequestException("Валюта " + toCode + " не найдена в ответе API."); //сообщает об отсутствующей валюте
            }
            double rate = rates.get(toCode).getAsDouble(); //извлекает числовое значение курса
            if (rate <= 0) { //проверяет корректность положительного курса
                throw new ApiRequestException("Получен некорректный курс: " + rate); //отбраковывает нулевой или отрицательный курс
            }
            return rate; //возвращает найденный курс
        } catch (JsonParseException | IllegalStateException | UnsupportedOperationException e) { //ловит ошибки формата JSON
            throw new ApiRequestException("Ошибка разбора ответа ExchangeRate-API.", e); //оборачивает в собственное исключение
        }
    }

    private double fetchCryptoPrice(String coinId, String fiatLower) throws ApiRequestException { //запрашивает текущую цену монеты в фиате
        String url = "https://api.coingecko.com/api/v3/simple/price?ids=" + coinId + "&vs_currencies=" + fiatLower; //формирует URL CoinGecko simple/price
        String body = sendGet(url); //выполняет GET-запрос
        try { //блок разбора ответа
            JsonObject root = JsonParser.parseString(body).getAsJsonObject(); //разбирает JSON в объект
            if (!root.has(coinId) || !root.getAsJsonObject(coinId).has(fiatLower)) { //проверяет наличие монеты и целевого фиата
                throw new ApiRequestException("Курс для " + coinId + "/" + fiatLower + " не найден."); //выбрасывает исключение
            }
            double price = root.getAsJsonObject(coinId).get(fiatLower).getAsDouble(); //читает цену монеты
            if (price <= 0) { //проверяет положительность цены
                throw new ApiRequestException("Получена некорректная цена от CoinGecko."); //выбрасывает исключение
            }
            return price; //возвращает цену
        } catch (JsonParseException | IllegalStateException | UnsupportedOperationException e) { //ловит ошибки парсинга JSON
            throw new ApiRequestException("Ошибка разбора ответа CoinGecko.", e); //оборачивает в ApiRequestException
        }
    }

    private double fetchCryptoToCryptoRate(String fromId, String toId) throws ApiRequestException { //запрашивает обе монеты в USD одним HTTP-вызовом
        String url = "https://api.coingecko.com/api/v3/simple/price?ids=" + fromId + "," + toId + "&vs_currencies=usd"; //один запрос экономит лимит CoinGecko
        String body = sendGet(url); //выполняет GET-запрос
        try { //блок разбора ответа
            JsonObject root = JsonParser.parseString(body).getAsJsonObject(); //парсит корневой JSON-объект
            if (!root.has(fromId) || !root.has(toId)) { //проверяет что вернулись обе монеты
                throw new ApiRequestException("Не найдены данные для выбранной криптопары."); //выбрасывает исключение
            }
            double fromUsd = root.getAsJsonObject(fromId).get("usd").getAsDouble(); //достаёт цену первой монеты в USD
            double toUsd = root.getAsJsonObject(toId).get("usd").getAsDouble(); //достаёт цену второй монеты в USD
            if (fromUsd <= 0 || toUsd <= 0) { //проверяет обе цены перед делением
                throw new ApiRequestException("Получены некорректные цены от CoinGecko."); //выбрасывает исключение
            }
            return fromUsd / toUsd; //возвращает кросс-курс
        } catch (JsonParseException | IllegalStateException | UnsupportedOperationException e) { //ловит ошибки структуры JSON
            throw new ApiRequestException("Ошибка разбора кросс-курса CoinGecko.", e); //оборачивает в ApiRequestException
        }
    }

    private Map<String, Double> fetchFiatHistory(String fromCode, String toCode, int days) throws ApiRequestException { //загружает историю фиатной пары через Frankfurter
        if ("RUB".equals(fromCode) || "RUB".equals(toCode)) { //ЕЦБ не публикует RUB, поэтому Frankfurter её не вернёт
            throw new ApiRequestException("Исторический график для фиатной пары с RUB недоступен в бесплатном API Frankfurter."); //предупреждает пользователя
        }
        LocalDate end = LocalDate.now(); //берёт сегодняшнюю дату как конец интервала
        LocalDate start = end.minusDays(days); //вычитает нужное число дней для начала интервала
        String url = "https://api.frankfurter.dev/v1/" + start.format(DATE_FORMAT) + ".." + end.format(DATE_FORMAT) + "?base=" + fromCode + "&symbols=" + toCode; //собирает URL диапазона дат
        String body = sendGet(url); //выполняет GET-запрос
        try { //блок разбора ответа
            JsonObject root = JsonParser.parseString(body).getAsJsonObject(); //парсит JSON-ответ
            JsonObject rates = root.getAsJsonObject("rates"); //достаёт словарь "дата -> курсы"
            if (rates == null || rates.size() == 0) { //проверяет что история не пустая
                throw new ApiRequestException("Сервис Frankfurter вернул пустую историю."); //выбрасывает исключение
            }
            TreeMap<String, Double> sorted = new TreeMap<>(); //TreeMap автоматически отсортирует даты по возрастанию
            for (Map.Entry<String, JsonElement> entry : rates.entrySet()) { //перебирает записи по датам
                JsonObject dayRates = entry.getValue().getAsJsonObject(); //достаёт объект курсов конкретного дня
                if (dayRates.has(toCode)) { //проверяет наличие целевой валюты в этом дне
                    sorted.put(entry.getKey(), dayRates.get(toCode).getAsDouble()); //добавляет пару дата-курс
                }
            }
            return new LinkedHashMap<>(sorted); //возвращает историю в отсортированном порядке
        } catch (JsonParseException | IllegalStateException | UnsupportedOperationException e) { //ловит ошибки формата JSON
            throw new ApiRequestException("Ошибка разбора истории Frankfurter API.", e); //оборачивает в ApiRequestException
        }
    }

    private Map<String, Double> fetchCryptoHistory(String coinId, String vsCurrency, int days) throws ApiRequestException { //загружает график цены монеты с CoinGecko
        String url = "https://api.coingecko.com/api/v3/coins/" + coinId + "/market_chart?vs_currency=" + vsCurrency + "&days=" + days; //формирует URL market_chart
        String body = sendGet(url); //выполняет GET-запрос
        try { //блок разбора ответа
            JsonObject root = JsonParser.parseString(body).getAsJsonObject(); //парсит JSON-ответ
            JsonArray prices = root.getAsJsonArray("prices"); //извлекает массив точек [timestamp, price]
            if (prices == null || prices.isEmpty()) { //проверяет наличие точек графика
                throw new ApiRequestException("CoinGecko вернул пустой список исторических цен."); //выбрасывает исключение
            }
            TreeMap<String, Double> daily = new TreeMap<>(); //схлопывает точки в одну актуальную цену на каждую дату
            for (JsonElement element : prices) { //обходит все элементы массива prices
                JsonArray point = element.getAsJsonArray(); //достаёт пару [время_мс, цена]
                long timestampMs = point.get(0).getAsLong(); //читает отметку времени в миллисекундах
                double price = point.get(1).getAsDouble(); //читает цену в этот момент
                String dayKey = Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault()).toLocalDate().format(DATE_FORMAT); //переводит время в строку даты гггг-ММ-дд
                daily.put(dayKey, price); //перезаписывает цену дня самой свежей точкой
            }
            return new LinkedHashMap<>(daily); //возвращает отсортированные точки по дням
        } catch (JsonParseException | IllegalStateException | UnsupportedOperationException e) { //ловит ошибки JSON
            throw new ApiRequestException("Ошибка разбора графика CoinGecko.", e); //оборачивает в ApiRequestException
        }
    }

    private String sendGet(String url) throws ApiRequestException { //единый метод отправки HTTP GET-запросов
        HttpRequest request = HttpRequest.newBuilder() //начинает сборку HTTP-запроса
                .uri(URI.create(url)) //задаёт адрес назначения
                .timeout(Duration.ofSeconds(15)) //ограничивает ожидание ответа 15 секундами
                .header("Accept", "application/json") //просит сервер вернуть данные в формате JSON
                .header("User-Agent", "JavaCurrencyConverter/1.0") //добавляет понятный заголовок клиента
                .GET() //указывает метод GET
                .build(); //формирует итоговый HttpRequest
        try { //блок отправки сетевого запроса
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString()); //отправляет запрос и читает ответ как строку
            int status = response.statusCode(); //получает HTTP-код ответа
            if (status == 429) { //код 429 означает превышение лимита запросов
                throw new ApiRequestException("Превышен лимит запросов API (HTTP 429). Подождите минуту."); //возвращает понятную подсказку
            }
            if (status != 200) { //любой код кроме 200 считается ошибкой
                throw new ApiRequestException("Ошибка сетевого API. Код ответа HTTP: " + status); //выбрасывает исключение с кодом
            }
            return response.body(); //возвращает JSON-текст ответа
        } catch (InterruptedException e) { //если поток запроса был прерван
            Thread.currentThread().interrupt(); //восстанавливает флаг прерывания потока
            throw new ApiRequestException("Сетевой запрос был прерван.", e); //выбрасывает исключение API
        } catch (IOException e) { //если нет интернета или сервер недоступен
            throw new ApiRequestException("Ошибка соединения с API: " + e.getMessage(), e); //выбрасывает исключение API
        }
    }
}

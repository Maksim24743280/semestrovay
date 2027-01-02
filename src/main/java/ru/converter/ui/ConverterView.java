package ru.converter.ui;

import javafx.application.Platform; //импорт для безопасного обновления UI из фонового потока
import javafx.geometry.Insets; //импорт внутренних отступов
import javafx.geometry.Pos; //импорт выравнивания элементов
import javafx.scene.Parent; //импорт базового узла сцены
import javafx.scene.chart.CategoryAxis; //импорт оси категорий (даты)
import javafx.scene.chart.LineChart; //импорт линейного графика
import javafx.scene.chart.NumberAxis; //импорт числовой оси (курс)
import javafx.scene.chart.XYChart; //импорт серий и точек данных графика
import javafx.scene.control.Alert; //импорт диалоговых окон
import javafx.scene.control.Button; //импорт кнопок
import javafx.scene.control.ComboBox; //импорт выпадающих списков
import javafx.scene.control.Label; //импорт текстовых меток
import javafx.scene.control.ListView; //импорт списков для истории и избранного
import javafx.scene.control.TextField; //импорт текстового поля ввода суммы
import javafx.scene.layout.BorderPane; //импорт макета с областями top/center/right
import javafx.scene.layout.HBox; //импорт горизонтального контейнера
import javafx.scene.layout.Priority; //импорт приоритета растяжения элементов
import javafx.scene.layout.VBox; //импорт вертикального контейнера
import org.slf4j.Logger; //импорт интерфейса логгера SLF4J
import org.slf4j.LoggerFactory; //импорт фабрики логгеров SLF4J
import ru.converter.exception.ApiRequestException; //импорт исключения API
import ru.converter.exception.StorageException; //импорт исключения хранилища
import ru.converter.model.AppData; //импорт обёртки сохраняемых данных
import ru.converter.model.Asset; //импорт модели валюты
import ru.converter.model.ConversionRecord; //импорт модели записи истории
import ru.converter.service.RateService; //импорт сервиса курсов
import ru.converter.service.StorageService; //импорт сервиса JSON-файла

import java.time.LocalDateTime; //импорт текущей даты и времени
import java.time.format.DateTimeFormatter; //импорт форматтера даты-времени
import java.util.List; //импорт интерфейса List
import java.util.Map; //импорт интерфейса Map

public class ConverterView { //класс собирает интерфейс JavaFX и связывает его с сервисами
    private static final Logger logger = LoggerFactory.getLogger(ConverterView.class); //логгер для этого класса
    private static final DateTimeFormatter RECORD_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss"); //формат времени в истории

    private final RateService rateService; //ссылка на сервис сетевых запросов
    private final StorageService storageService; //ссылка на сервис хранения JSON
    private final AppData appData; //текущие данные истории и избранного
    private final List<Asset> assets; //справочник доступных валют и криптовалют

    private final TextField amountField = new TextField("1"); //поле ввода суммы со значением 1 по умолчанию
    private final ComboBox<Asset> fromBox = new ComboBox<>(); //выпадающий список исходной валюты
    private final ComboBox<Asset> toBox = new ComboBox<>(); //выпадающий список целевой валюты
    private final ComboBox<String> periodBox = new ComboBox<>(); //выпадающий список периода графика
    private final Button convertButton = new Button("Конвертировать"); //кнопка выполнения конвертации
    private final Button chartButton = new Button("Обновить график"); //кнопка загрузки графика
    private final Label resultLabel = new Label("Результат: —"); //метка итогового результата
    private final Label statusLabel = new Label("Готово к работе."); //строка текущего статуса
    private final ListView<String> favoritesList = new ListView<>(); //визуальный список избранных пар
    private final ListView<ConversionRecord> historyList = new ListView<>(); //визуальный список истории
    private final LineChart<String, Number> chart; //график динамики курса

    public ConverterView(RateService rateService, StorageService storageService, AppData appData) { //конструктор представления
        this.rateService = rateService; //сохраняет сервис курсов
        this.storageService = storageService; //сохраняет сервис сохранения
        this.appData = appData; //сохраняет загруженные данные
        this.assets = createAssets(); //заполняет список валют и криптовалют

        CategoryAxis xAxis = new CategoryAxis(); //создаёт ось X для дат
        xAxis.setLabel("Дата"); //подписывает ось X
        NumberAxis yAxis = new NumberAxis(); //создаёт числовую ось Y для значений курса
        yAxis.setLabel("Курс"); //подписывает ось Y
        yAxis.setForceZeroInRange(false); //отключает принудительный ноль чтобы график был наглядным
        this.chart = new LineChart<>(xAxis, yAxis); //создаёт линейный график
        this.chart.setTitle("Динамика курса"); //задаёт заголовок графика
        this.chart.setAnimated(false); //отключает анимацию чтобы подписи оси X не накладывались при перерисовке
        this.chart.setLegendVisible(true); //показывает легенду с названием пары
    }

    public Parent buildRoot() { //строит и возвращает корневой контейнер окна
        fromBox.getItems().setAll(assets); //добавляет все активы в левый список
        toBox.getItems().setAll(assets); //добавляет все активы в правый список
        fromBox.setValue(findAsset("BTC")); //выбирает биткоин по умолчанию
        toBox.setValue(findAsset("USD")); //выбирает доллар США по умолчанию

        periodBox.getItems().addAll("7 дней", "30 дней"); //добавляет варианты периода графика
        periodBox.setValue("7 дней"); //выбирает 7 дней по умолчанию

        favoritesList.getItems().setAll(appData.getFavorites()); //заполняет избранное из JSON-данных
        historyList.getItems().setAll(appData.getHistory()); //заполняет историю из JSON-данных

        Button swapButton = new Button("⇄"); //кнопка обмена валют местами
        swapButton.setOnAction(e -> swapAssets()); //привязывает обработчик обмена валют

        Button addFavoriteButton = new Button("В избранное"); //кнопка добавления пары в избранное
        addFavoriteButton.setOnAction(e -> addCurrentPairToFavorites()); //привязывает обработчик добавления

        Button removeFavoriteButton = new Button("Удалить пару"); //кнопка удаления выбранной избранной пары
        removeFavoriteButton.setOnAction(e -> removeSelectedFavorite()); //привязывает обработчик удаления

        Button clearHistoryButton = new Button("Очистить историю"); //кнопка полной очистки истории
        clearHistoryButton.setOnAction(e -> clearHistory()); //привязывает обработчик очистки

        convertButton.setOnAction(e -> runConversion()); //привязывает кнопку конвертации к сетевому расчёту
        chartButton.setOnAction(e -> runLoadChart()); //привязывает кнопку графика к загрузке истории

        favoritesList.setOnMouseClicked(e -> applySelectedFavorite()); //клик по избранной паре подставляет её в поля

        amountField.setPrefWidth(110); //задаёт ширину поля ввода суммы
        resultLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;"); //выделяет строку результата жирным шрифтом
        statusLabel.setStyle("-fx-text-fill: #555555;"); //делает строку статуса спокойным серым цветом

        Label title = new Label("Конвертер валют и криптовалют"); //главный заголовок окна
        title.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;"); //оформляет шрифт заголовка

        HBox controlsRow = new HBox(8, new Label("Сумма:"), amountField, fromBox, swapButton, toBox, convertButton, addFavoriteButton); //собирает верхнюю строку ввода
        controlsRow.setAlignment(Pos.CENTER_LEFT); //выравнивает элементы по центру по вертикали

        VBox topBox = new VBox(8, title, controlsRow, resultLabel, statusLabel); //объединяет заголовок, контролы и результат
        topBox.setPadding(new Insets(12)); //задаёт отступы вокруг верхней панели

        HBox chartControls = new HBox(8, new Label("Период:"), periodBox, chartButton); //строка управления графиком
        chartControls.setAlignment(Pos.CENTER_LEFT); //выравнивает элементы управления графиком

        VBox centerBox = new VBox(8, chartControls, chart); //размещает панель периода над графиком
        centerBox.setPadding(new Insets(0, 12, 12, 12)); //задаёт отступы вокруг области графика
        VBox.setVgrow(chart, Priority.ALWAYS); //позволяет графику растягиваться по высоте окна

        HBox favButtons = new HBox(8, removeFavoriteButton); //строка с кнопкой удаления избранного
        HBox histButtons = new HBox(8, clearHistoryButton); //строка с кнопкой очистки истории

        VBox rightBox = new VBox(8, new Label("Избранные пары (клик для выбора):"), favoritesList, favButtons, new Label("История конвертаций:"), historyList, histButtons); //боковая панель списков
        rightBox.setPadding(new Insets(0, 12, 12, 0)); //задаёт отступы справа и снизу
        rightBox.setPrefWidth(360); //фиксирует удобную ширину правой колонки
        VBox.setVgrow(favoritesList, Priority.SOMETIMES); //позволяет списку избранного сжиматься и расти
        VBox.setVgrow(historyList, Priority.ALWAYS); //отдаёт больше высоты списку истории

        BorderPane root = new BorderPane(); //создаёт основной каркас окна
        root.setTop(topBox); //кладёт панель ввода наверх
        root.setCenter(centerBox); //кладёт график в центр
        root.setRight(rightBox); //кладёт избранное и историю справа
        return root; //возвращает собранное дерево интерфейса
    }

    private void swapAssets() { //меняет местами исходную и целевую валюты
        Asset from = fromBox.getValue(); //запоминает текущую исходную валюту
        Asset to = toBox.getValue(); //запоминает текущую целевую валюту
        fromBox.setValue(to); //подставляет целевую в левый список
        toBox.setValue(from); //подставляет исходную в правый список
        logger.info("Пользователь поменял валюты местами: {} -> {}", to.getCode(), from.getCode()); //пишет действие в консоль
    }

    private void addCurrentPairToFavorites() { //добавляет текущую пару в избранное и сохраняет JSON
        Asset from = fromBox.getValue(); //берёт исходную валюту
        Asset to = toBox.getValue(); //берёт целевую валюту
        String pair = from.getCode() + "->" + to.getCode(); //формирует строковый код пары
        if (appData.getFavorites().contains(pair)) { //проверяет нет ли уже такой пары
            statusLabel.setText("Пара " + pair + " уже есть в избранном."); //обновляет строку статуса
            return; //выходит без дублирования
        }
        appData.getFavorites().add(pair); //добавляет пару в модель данных
        favoritesList.getItems().setAll(appData.getFavorites()); //обновляет отображение списка
        saveData(); //записывает изменения в converter_data.json
        logger.info("Пользователь добавил пару в избранное: {}", pair); //логирует действие в консоль
        statusLabel.setText("Пара " + pair + " добавлена в избранное."); //уведомляет пользователя в статусе
    }

    private void removeSelectedFavorite() { //удаляет выделенную пару из избранного
        String selected = favoritesList.getSelectionModel().getSelectedItem(); //читает выделенную строку
        if (selected == null) { //если пользователь ничего не выделил
            return; //ничего не делает
        }
        appData.getFavorites().remove(selected); //удаляет пару из модели
        favoritesList.getItems().setAll(appData.getFavorites()); //обновляет список на экране
        saveData(); //сохраняет обновлённый JSON
        logger.info("Пользователь удалил пару из избранного: {}", selected); //пишет действие в консоль
        statusLabel.setText("Пара " + selected + " удалена из избранного."); //обновляет статус
    }

    private void applySelectedFavorite() { //подставляет кликнутую избранную пару в выпадающие списки
        String selected = favoritesList.getSelectionModel().getSelectedItem(); //получает выбранную строку
        if (selected == null || !selected.contains("->")) { //проверяет что строка не пустая и содержит разделитель
            return; //выходит если строка не подходит
        }
        String[] parts = selected.split("->"); //делит пару на два тикера
        fromBox.setValue(findAsset(parts[0])); //устанавливает исходную валюту
        toBox.setValue(findAsset(parts[1])); //устанавливает целевую валюту
        logger.info("Пользователь выбрал избранную пару: {}", selected); //логирует выбор в консоль
        statusLabel.setText("Выбрана пара " + selected + "."); //обновляет статус
    }

    private void clearHistory() { //полностью очищает историю конвертаций
        appData.getHistory().clear(); //удаляет все записи из модели
        historyList.getItems().clear(); //очищает отображаемый список
        saveData(); //сохраняет пустую историю в файл
        logger.info("Пользователь очистил историю конвертаций."); //пишет действие в консоль
        statusLabel.setText("История очищена."); //обновляет строку статуса
    }

    private void runConversion() { //проверяет сумму и запускает запрос курса в фоновом потоке
        String rawAmount = amountField.getText().trim().replace(',', '.'); //читает сумму и заменяет запятую на точку
        double amount; //переменная для распарсенной суммы
        try { //пробует преобразовать текст в число
            amount = Double.parseDouble(rawAmount); //парсит строку в double
            if (!Double.isFinite(amount) || amount <= 0) { //проверяет что число конечное и больше нуля
                throw new NumberFormatException("Сумма должна быть положительной"); //переводит в обработку ошибки ввода
            }
        } catch (NumberFormatException e) { //если введены буквы или отрицательное число
            logger.warn("Некорректный ввод суммы: {}", rawAmount); //пишет предупреждение в консоль
            showAlert(Alert.AlertType.WARNING, "Ошибка ввода", "Введите положительное число."); //показывает диалог пользователю
            return; //останавливает конвертацию
        }

        Asset from = fromBox.getValue(); //фиксирует исходную валюту для потока
        Asset to = toBox.getValue(); //фиксирует целевую валюту для потока
        setButtonsDisabled(true); //блокирует кнопки на время сетевого запроса
        statusLabel.setText("Загрузка курса " + from.getCode() + " -> " + to.getCode() + "..."); //показывает статус загрузки
        logger.info("Пользователь запросил конвертацию: {} {} -> {}", amount, from.getCode(), to.getCode()); //логирует действие

        Thread worker = new Thread(() -> { //создаёт фоновый поток чтобы не зависало окно JavaFX
            try { //блок сетевой работы
                double rate = rateService.getRate(from, to); //запрашивает актуальный курс по сети
                double result = amount * rate; //вычисляет итоговую сумму
                String now = LocalDateTime.now().format(RECORD_TIME); //фиксирует дату и время расчёта
                ConversionRecord record = new ConversionRecord(now, from.getCode(), to.getCode(), amount, rate, result); //создаёт запись истории
                Platform.runLater(() -> { //возвращается в поток интерфейса JavaFX
                    resultLabel.setText("Результат: " + ConversionRecord.formatNumber(amount) + " " + from.getCode() + " = " + ConversionRecord.formatNumber(result) + " " + to.getCode() + " (курс: " + ConversionRecord.formatNumber(rate) + ")"); //выводит итог
                    appData.getHistory().add(0, record); //добавляет новую запись в начало списка
                    historyList.getItems().setAll(appData.getHistory()); //обновляет визуальную историю
                    saveData(); //сохраняет историю в JSON
                    statusLabel.setText("Курс успешно получен."); //обновляет статус
                    setButtonsDisabled(false); //разблокирует кнопки
                    logger.info("Конвертация завершена: {}", record); //пишет результат в консоль
                });
            } catch (ApiRequestException ex) { //ловит ошибки сети и API
                logger.error("Ошибка при получении курса {}->{}: {}", from.getCode(), to.getCode(), ex.getMessage(), ex); //пишет ошибку в файл logs/errors.log
                Platform.runLater(() -> { //переходит в поток UI для показа ошибки
                    statusLabel.setText("Ошибка загрузки курса."); //обновляет статус
                    setButtonsDisabled(false); //возвращает активность кнопкам
                    showAlert(Alert.AlertType.ERROR, "Ошибка API", ex.getMessage()); //показывает окно с ошибкой
                });
            }
        }, "rate-worker"); //задаёт имя фонового потока
        worker.setDaemon(true); //поток не помешает закрытию программы
        worker.start(); //запускает фоновый поток
    }

    private void runLoadChart() { //запускает загрузку истории курса и обновляет LineChart
        Asset from = fromBox.getValue(); //фиксирует исходную валюту
        Asset to = toBox.getValue(); //фиксирует целевую валюту
        int days = "30 дней".equals(periodBox.getValue()) ? 30 : 7; //определяет количество дней по выбору пользователя
        setButtonsDisabled(true); //блокирует кнопки на время запроса
        statusLabel.setText("Загрузка графика " + from.getCode() + "/" + to.getCode() + " за " + days + " дн..."); //показывает статус
        logger.info("Пользователь запросил график {}/{} за {} дней.", from.getCode(), to.getCode(), days); //логирует действие

        Thread worker = new Thread(() -> { //создаёт фоновый поток для загрузки истории
            try { //блок сетевого запроса истории
                Map<String, Double> points = rateService.getHistory(from, to, days); //получает точки дата-курс
                Platform.runLater(() -> { //обновляет график в потоке JavaFX
                    XYChart.Series<String, Number> series = new XYChart.Series<>(); //создаёт новую серию данных графика
                    series.setName(from.getCode() + " -> " + to.getCode() + " (" + days + " дн.)"); //подписывает легенду линии
                    for (Map.Entry<String, Double> entry : points.entrySet()) { //перебирает полученные точки по датам
                        String shortDate = entry.getKey().substring(5); //укорачивает дату гггг-ММ-дд до ММ-дд для удобства на оси
                        series.getData().add(new XYChart.Data<>(shortDate, entry.getValue())); //добавляет точку на линию
                    }
                    chart.getData().clear(); //стирает старый график
                    chart.getData().add(series); //отображает новую серию данных
                    statusLabel.setText("График обновлён (" + points.size() + " точек)."); //обновляет строку статуса
                    setButtonsDisabled(false); //разблокирует кнопки
                    logger.info("График {}/{} построен, точек: {}", from.getCode(), to.getCode(), points.size()); //пишет успех в консоль
                });
            } catch (ApiRequestException ex) { //перехватывает ошибки API или неподдерживаемые пары
                logger.error("Ошибка при загрузке графика {}->{}: {}", from.getCode(), to.getCode(), ex.getMessage(), ex); //пишет ошибку в logs/errors.log
                Platform.runLater(() -> { //переключается в UI-поток
                    statusLabel.setText("Не удалось построить график."); //обновляет статус
                    setButtonsDisabled(false); //разблокирует кнопки
                    showAlert(Alert.AlertType.ERROR, "Ошибка графика", ex.getMessage()); //показывает сообщение пользователю
                });
            }
        }, "chart-worker"); //задаёт имя потока загрузки графика
        worker.setDaemon(true); //делает поток демоном
        worker.start(); //запускает поток
    }

    private void saveData() { //общий помощник сохранения AppData в JSON
        try { //пробует записать файл
            storageService.save(appData); //вызывает сохранение сервиса
        } catch (StorageException ex) { //если запись не удалась
            logger.error("Ошибка сохранения данных: {}", ex.getMessage(), ex); //пишет ошибку в файл логов
            showAlert(Alert.AlertType.ERROR, "Ошибка сохранения", ex.getMessage()); //уведомляет пользователя
        }
    }

    private void setButtonsDisabled(boolean disabled) { //включает или отключает кнопки сетевых запросов
        convertButton.setDisable(disabled); //управляет состоянием кнопки конвертации
        chartButton.setDisable(disabled); //управляет состоянием кнопки графика
    }

    private void showAlert(Alert.AlertType type, String title, String message) { //показывает стандартное окно уведомления JavaFX
        Alert alert = new Alert(type); //создаёт окно заданного типа
        alert.setTitle(title); //задаёт заголовок окна
        alert.setHeaderText(null); //убирает лишний подзаголовок
        alert.setContentText(message); //задаёт текст сообщения
        alert.showAndWait(); //показывает окно и ждёт закрытия
    }

    private Asset findAsset(String code) { //ищет актив по его тикеру
        for (Asset asset : assets) { //перебирает весь справочник
            if (asset.getCode().equals(code)) { //сравнивает тикер
                return asset; //возвращает найденный актив
            }
        }
        return assets.get(0); //если вдруг тикер не найден, возвращает первый элемент
    }

    private List<Asset> createAssets() { //формирует список поддерживаемых фиатов и криптовалют
        return List.of( //создаёт неизменяемый список объектов Asset
                new Asset("USD", "Доллар США", null, false), //фиатная валюта USD
                new Asset("EUR", "Евро", null, false), //фиатная валюта EUR
                new Asset("RUB", "Российский рубль", null, false), //фиатная валюта RUB
                new Asset("GBP", "Фунт стерлингов", null, false), //фиатная валюта GBP
                new Asset("CNY", "Китайский юань", null, false), //фиатная валюта CNY
                new Asset("JPY", "Японская иена", null, false), //фиатная валюта JPY
                new Asset("BTC", "Биткоин", "bitcoin", true), //криптовалюта Bitcoin с id из CoinGecko
                new Asset("ETH", "Эфириум", "ethereum", true), //криптовалюта Ethereum
                new Asset("SOL", "Солана", "solana", true), //криптовалюта Solana
                new Asset("USDT", "Tether USD", "tether", true), //стейблкоин Tether
                new Asset("BNB", "BNB", "binancecoin", true), //криптовалюта BNB
                new Asset("LTC", "Лайткоин", "litecoin", true), //криптовалюта Litecoin
                new Asset("DOGE", "Dogecoin", "dogecoin", true) //криптовалюта Dogecoin
        );
    }
}

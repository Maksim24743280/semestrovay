package ru.converter.model;

import java.util.Objects; //импорт утилиты для безопасного сравнения и вычисления hashCode

public class Asset { //класс описывает одну валюту или криптовалюту
    private final String code; //короткий тикер валюты (например USD или BTC)
    private final String name; //понятное название валюты на русском языке
    private final String apiId; //идентификатор монеты в CoinGecko (для фиата null)
    private final boolean crypto; //флаг true если это криптовалюта и false если фиат

    public Asset(String code, String name, String apiId, boolean crypto) { //конструктор для создания актива
        this.code = code; //сохраняет тикер валюты
        this.name = name; //сохраняет название валюты
        this.apiId = apiId; //сохраняет идентификатор для CoinGecko
        this.crypto = crypto; //сохраняет признак криптовалюты
    }

    public String getCode() { //геттер тикера валюты
        return code; //возвращает тикер
    }

    public String getName() { //геттер названия валюты
        return name; //возвращает название
    }

    public String getApiId() { //геттер идентификатора монеты
        return apiId; //возвращает apiId для запросов к CoinGecko
    }

    public boolean isCrypto() { //проверка является ли актив криптовалютой
        return crypto; //возвращает true для крипты и false для фиата
    }

    @Override //переопределяет строковое представление для выпадающих списков JavaFX
    public String toString() { //метод формирует текст элемента в ComboBox
        String typeLabel = crypto ? "[крипто]" : "[фиат]"; //выбирает подпись типа валюты
        return code + " — " + name + " " + typeLabel; //склеивает тикер, имя и тип валюты
    }

    @Override //переопределяет сравнение двух объектов Asset
    public boolean equals(Object obj) { //метод проверки равенства активов
        if (this == obj) { //проверяет ссылку на тот же самый объект
            return true; //если ссылка совпадает, объекты равны
        }
        if (!(obj instanceof Asset other)) { //проверяет тип объекта и сразу приводит его к Asset
            return false; //если тип другой, объекты не равны
        }
        return Objects.equals(code, other.code); //сравнивает активы по их тикеру
    }

    @Override //переопределяет хеш-код в паре с equals
    public int hashCode() { //метод возвращает хеш-код актива
        return Objects.hash(code); //вычисляет хеш на основе тикера валюты
    }
}

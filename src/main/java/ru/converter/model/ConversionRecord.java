package ru.converter.model;

import java.util.Locale; //импорт Locale для форматирования чисел через точку

public class ConversionRecord { //класс хранит одну запись истории конвертации
    private String timestamp; //дата и время операции в виде строки (чтобы Gson не конфликтовал с java.time)
    private String fromCode; //код исходной валюты
    private String toCode; //код целевой валюты
    private double amount; //введённая пользователем сумма
    private double rate; //курс обмена одной единицы исходной валюты
    private double result; //итоговая сумма после конвертации

    public ConversionRecord() { //пустой конструктор нужен библиотеке Gson при чтении JSON
    }

    public ConversionRecord(String timestamp, String fromCode, String toCode, double amount, double rate, double result) { //полный конструктор записи
        this.timestamp = timestamp; //сохраняет дату и время
        this.fromCode = fromCode; //сохраняет исходную валюту
        this.toCode = toCode; //сохраняет целевую валюту
        this.amount = amount; //сохраняет исходную сумму
        this.rate = rate; //сохраняет курс
        this.result = result; //сохраняет результат расчёта
    }

    public String getTimestamp() { //геттер даты и времени
        return timestamp; //возвращает строку с временем
    }

    public String getFromCode() { //геттер исходного тикера
        return fromCode; //возвращает исходный тикер
    }

    public String getToCode() { //геттер целевого тикера
        return toCode; //возвращает целевой тикер
    }

    public double getAmount() { //геттер исходной суммы
        return amount; //возвращает исходную сумму
    }

    public double getRate() { //геттер курса обмена
        return rate; //возвращает курс
    }
    public double getResult() { //геттер итоговой суммы
        return result; //возвращает результат
    }

    public static String formatNumber(double value) { //статический помощник для красивого вывода дробных чисел
        double abs = Math.abs(value); //берёт модуль числа для выбора точности
        if (abs == 0.0) { //если значение равно нулю
            return "0"; //возвращает простой ноль
        }
        if (abs >= 1.0) { //для чисел от единицы и выше
            return String.format(Locale.US, "%.2f", value); //оставляет 2 знака после точки
        }
        if (abs >= 0.001) { //для небольших дробных значений
            return String.format(Locale.US, "%.6f", value); //оставляет 6 знаков после точки
        }
        return String.format(Locale.US, "%.8f", value); //для очень маленьких крипто-значений оставляет 8 знаков
    }

    @Override //переопределяет вывод строки в ListView истории
    public String toString() { //формирует читаемое описание операции
        return "[" + timestamp + "] " + formatNumber(amount) + " " + fromCode + " -> " + formatNumber(result) + " " + toCode + " (курс: " + formatNumber(rate) + ")"; //собирает всю строку записи истории
    }
}

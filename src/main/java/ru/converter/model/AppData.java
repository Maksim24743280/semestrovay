package ru.converter.model;

import java.util.ArrayList; //импорт реализации списка ArrayList
import java.util.List; //импорт интерфейса List

public class AppData { //обёртка для всех сохраняемых данных в одном JSON-файле
    private List<ConversionRecord> history = new ArrayList<>(); //список истории выполненных конвертаций
    private List<String> favorites = new ArrayList<>(); //список избранных пар в формате "BTC->USD"

    public List<ConversionRecord> getHistory() { //геттер списка истории
        return history; //возвращает список записей истории
    }

    public void setHistory(List<ConversionRecord> history) { //сеттер списка истории
        this.history = history; //сохраняет переданный список истории
    }

    public List<String> getFavorites() { //геттер списка избранных пар
        return favorites; //возвращает список избранных пар
    }

    public void setFavorites(List<String> favorites) { //сеттер списка избранных пар
        this.favorites = favorites; //сохраняет переданный список избранных пар
    }
}

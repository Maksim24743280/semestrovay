package ru.converter;

public class Launcher { //вспомогательный класс для запуска из IDE без VM-опций module-path
    public static void main(String[] args) { //точка входа для прямого запуска из IDE
        MainApp.main(args); //вызывает запуск основного класса JavaFX
    }
}

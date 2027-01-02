package ru.converter;

import javafx.application.Application; //импорт базового класса JavaFX-приложения
import javafx.scene.Scene; //импорт сцены (содержимого окна)
import javafx.scene.control.Alert; //импорт диалога ошибок загрузки
import javafx.stage.Stage; //импорт главного окна Stage
import org.slf4j.Logger; //импорт интерфейса логгера SLF4J
import org.slf4j.LoggerFactory; //импорт фабрики логгеров SLF4J
import ru.converter.exception.StorageException; //импорт исключения хранилища
import ru.converter.model.AppData; //импорт модели данных приложения
import ru.converter.service.RateService; //импорт сервиса курсов
import ru.converter.service.StorageService; //импорт сервиса JSON-файла
import ru.converter.ui.ConverterView; //импорт сборщика интерфейса

public class MainApp extends Application { //главный класс приложения JavaFX
    private static final Logger logger = LoggerFactory.getLogger(MainApp.class); //логгер запуска и остановки
    private static final String DATA_FILE = "converter_data.json"; //имя файла для сохранения истории и избранного

    @Override //переопределяет метод запуска окна JavaFX
    public void start(Stage primaryStage) { //вызывается средой JavaFX при старте приложения
        logger.info("Запуск приложения «Конвертер валют и криптовалют»."); //пишет событие старта в консоль
        StorageService storageService = new StorageService(DATA_FILE); //создаёт сервис работы с JSON-файлом
        AppData appData; //объявляет переменную для загруженных данных
        try { //пробует загрузить сохранённые данные с диска
            appData = storageService.load(); //читает историю и избранное из файла
            logger.info("Загружено записей истории: {}, избранных пар: {}", appData.getHistory().size(), appData.getFavorites().size()); //выводит статистику загрузки в консоль
        } catch (StorageException ex) { //если JSON-файл повреждён или недоступен
            logger.error("Ошибка загрузки файла данных при старте: {}", ex.getMessage(), ex); //пишет ошибку в logs/errors.log
            appData = new AppData(); //продолжает работу с пустыми данными
            Alert alert = new Alert(Alert.AlertType.WARNING); //создаёт предупреждающее окно
            alert.setTitle("Ошибка загрузки"); //заголовок окна
            alert.setHeaderText(null); //убирает подзаголовок
            alert.setContentText(ex.getMessage() + "\nЗапущена пустая база."); //поясняет проблему пользователю
            alert.showAndWait(); //показывает предупреждение
        }

        RateService rateService = new RateService(); //создаёт сервис запросов к API
        ConverterView view = new ConverterView(rateService, storageService, appData); //создаёт контроллер и разметку интерфейса
        Scene scene = new Scene(view.buildRoot(), 1050, 620); //создаёт сцену размером 1050 на 620 пикселей
        primaryStage.setTitle("Конвертер валют и криптовалют"); //устанавливает заголовок окна
        primaryStage.setScene(scene); //привязывает сцену к окну
        primaryStage.show(); //отображает окно на экране
    }

    @Override //переопределяет метод вызываемый при закрытии окна
    public void stop() { //метод корректного завершения работы
        logger.info("Приложение остановлено пользователем."); //записывает закрытие приложения в консоль
    }

    public static void main(String[] args) { //стандартная точка входа Java
        launch(args); //передаёт управление запуском фреймворку JavaFX
    }
}

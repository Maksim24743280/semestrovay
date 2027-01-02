package ru.converter.service;

import com.google.gson.Gson; //импорт основного класса Gson
import com.google.gson.GsonBuilder; //импорт построителя Gson с форматированием
import com.google.gson.JsonSyntaxException; //импорт исключения неверного синтаксиса JSON
import ru.converter.exception.StorageException; //импорт собственного исключения хранилища
import ru.converter.model.AppData; //импорт класса данных приложения

import java.io.IOException; //импорт исключения ввода-вывода
import java.io.Reader; //импорт абстрактного читателя символов
import java.io.Writer; //импорт абстрактного писателя символов
import java.nio.charset.StandardCharsets; //импорт константы кодировки UTF-8
import java.nio.file.Files; //импорт утилит работы с файлами
import java.nio.file.Path; //импорт представления пути к файлу
import java.util.ArrayList; //импорт ArrayList для инициализации пустых списков

public class StorageService { //сервис чтения и записи JSON-файла с историей и избранным
    private final Path filePath; //путь к файлу сохранения данных
    private final Gson gson; //экземпляр Gson для преобразования объектов в JSON и обратно

    public StorageService(String fileName) { //конструктор принимает имя JSON-файла
        this.filePath = Path.of(fileName); //преобразует строковое имя в объект Path
        this.gson = new GsonBuilder().setPrettyPrinting().create(); //создаёт Gson с красивыми отступами в файле
    }

    public AppData load() throws StorageException { //загружает сохранённые данные с диска
        if (!Files.exists(filePath)) { //проверяет существует ли файл на диске
            return new AppData(); //если файла ещё нет, возвращает пустой объект данных
        }
        try (Reader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) { //открывает файл в UTF-8 с автозакрытием
            AppData data = gson.fromJson(reader, AppData.class); //читает JSON и превращает его в объект AppData
            if (data == null) { //проверяет не оказался ли файл пустым
                return new AppData(); //при пустом файле возвращает новый объект AppData
            }
            if (data.getHistory() == null) { //проверяет поле history на отсутствие в JSON
                data.setHistory(new ArrayList<>()); //создаёт пустой список чтобы избежать NullPointerException
            }
            if (data.getFavorites() == null) { //проверяет поле favorites на отсутствие в JSON
                data.setFavorites(new ArrayList<>()); //создаёт пустой список избранных пар
            }
            return data; //возвращает загруженные данные
        } catch (IOException | JsonSyntaxException e) { //перехватывает ошибки чтения или битого JSON
            throw new StorageException("Не удалось загрузить файл данных: " + filePath, e); //пробрасывает собственное исключение
        }
    }

    public void save(AppData data) throws StorageException { //сохраняет текущие данные в JSON-файл
        try (Writer writer = Files.newBufferedWriter(filePath, StandardCharsets.UTF_8)) { //открывает файл на перезапись в UTF-8
            gson.toJson(data, writer); //сериализует объект AppData в JSON и записывает в файл
        } catch (IOException e) { //перехватывает ошибки записи на диск
            throw new StorageException("Не удалось сохранить файл данных: " + filePath, e); //пробрасывает собственное исключение
        }
    }
}

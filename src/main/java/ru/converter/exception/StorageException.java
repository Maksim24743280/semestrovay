package ru.converter.exception;

public class StorageException extends ConverterException { //исключение для ошибок чтения и записи JSON-файла
    public StorageException(String message) { //конструктор с текстом ошибки хранилища
        super(message); //передаёт сообщение в ConverterException
    }

    public StorageException(String message, Throwable cause) { //конструктор с текстом и первопричиной ошибки
        super(message, cause); //передаёт сообщение и исходное исключение в ConverterException
    }
}

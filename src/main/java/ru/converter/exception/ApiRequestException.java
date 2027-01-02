package ru.converter.exception;

public class ApiRequestException extends ConverterException { //исключение для ошибок сети и ответов API
    public ApiRequestException(String message) { //конструктор с сообщением об ошибке API
        super(message); //передаёт сообщение в базовый класс ConverterException
    }

    public ApiRequestException(String message, Throwable cause) { //конструктор с сообщением и причиной сбоя
        super(message, cause); //передаёт сообщение и исходное исключение в ConverterException
    }
}
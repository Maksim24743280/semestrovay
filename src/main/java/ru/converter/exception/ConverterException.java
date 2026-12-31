package ru.converter.exception;

public class ConverterException extends Exception { //базовое проверяемое исключение приложения
    public ConverterException(String message) { //конструктор только с текстом ошибки
        super(message); //передаёт сообщение в родительский класс Exception
    } //закрывает конструктор с одним параметром

    public ConverterException(String message, Throwable cause) { //конструктор с текстом и первопричиной ошибки
        super(message, cause); //передаёт сообщение и исходное исключение в Exception
    }
}

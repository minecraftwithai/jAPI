package io.github.minecraftwithai.japi.data;

/** A data file says something jAPI cannot use. The message is written for the person who wrote the file. */
public final class DataException extends Exception {
    public DataException(String message) {
        super(message);
    }
}

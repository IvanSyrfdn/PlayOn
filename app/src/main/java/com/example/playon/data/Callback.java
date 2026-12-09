package com.example.playon.data;

/** Hasil operasi asinkron, selalu dipanggil di main thread. */
public interface Callback<T> {
    void onResult(T value);
}

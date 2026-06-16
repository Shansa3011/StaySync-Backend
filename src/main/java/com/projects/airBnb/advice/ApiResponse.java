package com.projects.airBnb.advice;

import lombok.Data;

import java.time.LocalDateTime;


@Data
public class ApiResponse<T> {
    //@JsonFormat(pattern="hh:mm:ss - dd-MM-yyyy")
    private LocalDateTime timeStamp;
    private T data;
    private ApiError erros;

    public ApiResponse() {
        this.timeStamp = LocalDateTime.now();
    }

    public ApiResponse(ApiError erros) {
        this();
        this.erros = erros;
    }

    public ApiResponse(T data) {
        this();
        this.data = data;
    }
}

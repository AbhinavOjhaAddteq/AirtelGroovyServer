package com.airtel.groovyrunner.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ScriptExecutionResponse {
    private boolean success;
    private String message;
    private Object result;
}

package com.airtel.groovyrunner.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ScriptExecutionRequest {
    private String fileName;
    private Object parameters;
}

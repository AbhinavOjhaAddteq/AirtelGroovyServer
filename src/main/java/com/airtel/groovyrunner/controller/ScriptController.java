package com.airtel.groovyrunner.controller;

import com.airtel.groovyrunner.dto.ScriptExecutionRequest;
import com.airtel.groovyrunner.dto.ScriptExecutionResponse;
import com.airtel.groovyrunner.service.GroovyScriptService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/scripts")
@RequiredArgsConstructor
@Slf4j
public class ScriptController {

    private final GroovyScriptService groovyScriptService;

    @PostMapping("/execute")
    public ResponseEntity<ScriptExecutionResponse> executeScript (
            @RequestBody ScriptExecutionRequest request) {

        try {
            log.info("Received script execution request for file: {}", request.getFileName());

            Object result = groovyScriptService.executeScript(
                    request.getFileName(),
                    request.getParameters()
            );

            return ResponseEntity.ok(new ScriptExecutionResponse(
                    true,
                    "Script executed successfully",
                    result
            ));

        } catch (Exception e) {
            log.error("Script execution failed", e);
            return ResponseEntity.badRequest()
                    .body(new ScriptExecutionResponse(
                            false,
                            "Script execution failed: " + e.getMessage(),
                            null
                    ));
        }
    }

    @GetMapping("/test")
    public ResponseEntity<ScriptExecutionResponse> test (
            @RequestBody ScriptExecutionRequest request) {

        try {
            log.info("Received script execution request for file: {}", request.getFileName());

//            Object result = groovyScriptService.executeScript(
//                    request.getFileName(),
//                    request.getParameters()
//            );

            return ResponseEntity.ok(new ScriptExecutionResponse(
                    true,
                    "Script executed successfully",
                    request.getParameters()
            ));

        } catch (Exception e) {
            log.error("Script execution failed", e);
            return ResponseEntity.badRequest()
                    .body(new ScriptExecutionResponse(
                            false,
                            "Script execution failed: " + e.getMessage(),
                            null
                    ));
        }
    }
}
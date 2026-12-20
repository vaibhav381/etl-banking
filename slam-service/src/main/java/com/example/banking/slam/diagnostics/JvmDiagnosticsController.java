package com.example.banking.slam.diagnostics;

import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/diagnostics")
@ConditionalOnProperty(prefix = "app.diagnostics", name = "enabled", havingValue = "true")
public class JvmDiagnosticsController {

    private final JvmDiagnosticsService diagnosticsService;

    public JvmDiagnosticsController(JvmDiagnosticsService diagnosticsService) {
        this.diagnosticsService = diagnosticsService;
    }

    @PostMapping("/heap/allocate")
    public ResponseEntity<Map<String, String>> allocateHeap(
            @RequestParam(defaultValue = "32") int megabytes) {
        if (megabytes < 1 || megabytes > 64) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "megabytes must be between 1 and 64"));
        }
        boolean allocated = diagnosticsService.allocateHeap(megabytes);
        if (!allocated) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "A diagnostic allocation is already retained; call /heap/clear first"));
        }
        return ResponseEntity.accepted()
                .body(Map.of("message", "Retained " + megabytes + " MiB for JVM heap inspection"));
    }

    @PostMapping("/heap/clear")
    public Map<String, String> clearHeap() {
        diagnosticsService.clearHeap();
        return Map.of("message", "Diagnostic heap allocation released; GC may reclaim it later");
    }

    @PostMapping("/deadlock")
    public ResponseEntity<Map<String, String>> createDeadlock() {
        boolean started = diagnosticsService.startDeadlock();
        if (!started) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "The diagnostic deadlock has already been started; restart SLAM to reset it"));
        }
        return ResponseEntity.accepted()
                .body(Map.of("message", "Two daemon threads are now deadlocked. Capture a thread dump, then restart SLAM."));
    }
}

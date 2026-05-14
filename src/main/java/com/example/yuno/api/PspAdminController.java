package com.example.yuno.api;

import com.example.yuno.psp.PspModeRequest;
import com.example.yuno.psp.PspRegistry;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
public class PspAdminController {
    private final PspRegistry pspRegistry;

    public PspAdminController(PspRegistry pspRegistry) {
        this.pspRegistry = pspRegistry;
    }

    @GetMapping("/psps")
    public List<Map<String, Object>> psps() {
        return pspRegistry.snapshot();
    }

    @PostMapping("/psps/{pspId}/mode")
    public Map<String, Object> updateMode(@PathVariable String pspId, @Valid @RequestBody PspModeRequest request) {
        return pspRegistry.findById(pspId)
                .map(psp -> {
                    psp.setMode(request.mode());
                    return Map.<String, Object>of("id", psp.id(), "mode", psp.mode());
                })
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "PSP not found"));
    }
}

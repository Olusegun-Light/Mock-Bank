package com.olusegunlight.mockbank.chaos;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/api/v1/chaos", produces = MediaType.APPLICATION_JSON_VALUE)
public class ChaosController {

    private final FaultInjector faults;

    public ChaosController(FaultInjector faults) {
        this.faults = faults;
    }

    @GetMapping
    ChaosProperties current() {
        return faults.current();
    }

    @PutMapping
    ChaosProperties update(@Valid @RequestBody ChaosSettingsRequest request) {
        faults.update(request.toProperties(faults.current().seed()));
        return faults.current();
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail invalidSettings(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }
}

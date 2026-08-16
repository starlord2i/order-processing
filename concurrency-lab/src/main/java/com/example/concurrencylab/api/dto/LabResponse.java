package com.example.concurrencylab.api.dto;

import com.example.concurrencylab.support.StepTrace;

import java.util.List;

public record LabResponse(
        String demo,
        long elapsedMs,
        String httpThread,
        Object result,
        List<StepTrace> steps,
        String explanation) {
}

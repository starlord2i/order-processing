package com.example.executorlab.api.dto;

import jakarta.validation.constraints.NotBlank;

public class AggregationRequest {

    @NotBlank
    private String productId;

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }
}

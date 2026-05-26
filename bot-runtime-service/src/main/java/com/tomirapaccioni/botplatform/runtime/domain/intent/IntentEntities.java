package com.tomirapaccioni.botplatform.runtime.domain.intent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntentEntities {
    private String productName;
    private String category;
    private String priceRange;
    private Integer quantity;
    private String date;
    private String time;
    private String personName;
    private String email;
    private String phone;
    private Double amount;
    private String orderId;
    private String customerId;
    private String location;
    private Map<String, Object> customEntities;
}

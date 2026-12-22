package com.healthcare.provider.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "healthcare_services")
public class HealthcareService {
    @Id
    private String id;
    @Indexed(unique = true)
    private String code;
    private String name;
    private String description;
    private String category;
    private boolean active = true;
}

package com.example.memoryassistant.entity;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Entity @Table(name = "site_metric_state") @Getter @Setter
public class SiteMetricStateEntity {
    @Id private String id;
    @Column(nullable = false) private Instant enabledAt;
}

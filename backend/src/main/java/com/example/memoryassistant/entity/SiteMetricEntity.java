package com.example.memoryassistant.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "site_metrics", indexes = @Index(name = "idx_site_metrics_day_kind", columnList = "metric_day,kind"))
@Getter @Setter
public class SiteMetricEntity {
    @Id @Column(length = 80) private String id;
    @Column(name = "metric_day", nullable = false) private LocalDate day;
    @Column(nullable = false, length = 24) private String kind;
    @Column(length = 64) private String visitor;
    @Column(length = 24) private String channel;
}

package com.example.memoryassistant.repository;

import com.example.memoryassistant.entity.SiteMetricEntity;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface SiteMetricRepository extends JpaRepository<SiteMetricEntity, String> {
    interface CountRow { LocalDate getDay(); String getKind(); String getChannel(); long getTotal(); long getVisitors(); }
    @Query("select m.day as day, m.kind as kind, m.channel as channel, count(m) as total, count(distinct m.visitor) as visitors "
        + "from SiteMetricEntity m where m.day between :start and :end group by m.day, m.kind, m.channel")
    List<CountRow> aggregate(@Param("start") LocalDate start, @Param("end") LocalDate end);
    long deleteByDayBefore(LocalDate day);
}

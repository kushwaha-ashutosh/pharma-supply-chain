package com.pharma.order.repository; 
import com.pharma.order.domain.ProcessedEvent; 
import java.util.UUID; 
import org.springframework.data.jpa.repository.JpaRepository; 
public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {} 

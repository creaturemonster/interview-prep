package com.interview.transaction.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "outbox_events")
public class OutboxEvent {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, unique = true)
  private String eventId;

  @Column(nullable = false)
  private String type;

  @Column(nullable = false)
  private Long transactionId;

  @Column(nullable = false, columnDefinition = "TEXT")
  private String payload;

  @Column(nullable = false)
  private boolean published;

  @Column(nullable = false)
  private Instant createdAt;

  public OutboxEvent() {
  }

  public OutboxEvent(String eventId, String type, Long transactionId, String payload, Instant createdAt) {
    this.eventId = eventId;
    this.type = type;
    this.transactionId = transactionId;
    this.payload = payload;
    this.createdAt = createdAt;
  }

  public Long getId() { return id; }
  public String getEventId() { return eventId; }
  public String getType() { return type; }
  public Long getTransactionId() { return transactionId; }
  public String getPayload() { return payload; }
  public boolean isPublished() { return published; }
  public void setPublished(boolean published) { this.published = published; }
  public Instant getCreatedAt() { return createdAt; }
}

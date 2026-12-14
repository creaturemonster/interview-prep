package com.interview.transaction.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "audit_log")
public class AuditLog {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false)
  private String actor;

  @Column(nullable = false)
  private Long transactionId;

  @Column(nullable = false)
  private String action;

  @Column(nullable = false)
  private Instant createdAt;

  public AuditLog() {
  }

  public AuditLog(String actor, Long transactionId, String action, Instant createdAt) {
    this.actor = actor;
    this.transactionId = transactionId;
    this.action = action;
    this.createdAt = createdAt;
  }

  public Long getId() { return id; }
  public String getActor() { return actor; }
  public Long getTransactionId() { return transactionId; }
  public String getAction() { return action; }
  public Instant getCreatedAt() { return createdAt; }
}

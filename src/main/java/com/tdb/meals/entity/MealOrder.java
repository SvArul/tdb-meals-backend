package com.tdb.meals.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "meal_orders")
public class MealOrder {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "centre_id", nullable = false, length = 64)
  private String centreId;

  @Column(name = "meal_date", nullable = false)
  private LocalDate mealDate;

  @Column(name = "pilgrim_name", nullable = false, length = 100)
  private String pilgrimName;

  @Column(name = "pilgrim_phone", nullable = false, length = 20)
  private String pilgrimPhone;

  @Column(name = "dining_hall", nullable = false, length = 100)
  private String diningHall;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 20)
  private OrderStatus status = OrderStatus.CONFIRMED;

  @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
  private BigDecimal totalAmount;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "cancelled_at")
  private Instant cancelledAt;

  @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<MealOrderItem> orderItems = new ArrayList<>();

  public MealOrder() {}

  @PrePersist
  protected void onCreate() {
    if (this.createdAt == null) {
      this.createdAt = Instant.now();
    }
    if (this.status == null) {
      this.status = OrderStatus.CONFIRMED;
    }
  }

  public void addItem(MealOrderItem item) {
    if (item == null) {
      return;
    }
    orderItems.add(item);
    item.setOrder(this);
  }

  public void removeItem(MealOrderItem item) {
    if (item == null) {
      return;
    }
    orderItems.remove(item);
    item.setOrder(null);
  }

  public Long getId() {
    return id;
  }

  public String getCentreId() {
    return centreId;
  }

  public void setCentreId(String centreId) {
    this.centreId = centreId;
  }

  public LocalDate getMealDate() {
    return mealDate;
  }

  public void setMealDate(LocalDate mealDate) {
    this.mealDate = mealDate;
  }

  public String getPilgrimName() {
    return pilgrimName;
  }

  public void setPilgrimName(String pilgrimName) {
    this.pilgrimName = pilgrimName;
  }

  public String getPilgrimPhone() {
    return pilgrimPhone;
  }

  public void setPilgrimPhone(String pilgrimPhone) {
    this.pilgrimPhone = pilgrimPhone;
  }

  public String getDiningHall() {
    return diningHall;
  }

  public void setDiningHall(String diningHall) {
    this.diningHall = diningHall;
  }

  public OrderStatus getStatus() {
    return status;
  }

  public void setStatus(OrderStatus status) {
    this.status = status;
  }

  public BigDecimal getTotalAmount() {
    return totalAmount;
  }

  public void setTotalAmount(BigDecimal totalAmount) {
    this.totalAmount = totalAmount;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
  }

  public Instant getCancelledAt() {
    return cancelledAt;
  }

  public void setCancelledAt(Instant cancelledAt) {
    this.cancelledAt = cancelledAt;
  }

  public List<MealOrderItem> getOrderItems() {
    return Collections.unmodifiableList(orderItems);
  }
}

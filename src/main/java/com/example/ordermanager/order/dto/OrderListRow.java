package com.example.ordermanager.order.dto;

import com.example.ordermanager.order.entity.Order;

/** Holds an order and its transaction-computed product summary for the Orders list view. */
public record OrderListRow(Order order, String displayProductSummary) {}

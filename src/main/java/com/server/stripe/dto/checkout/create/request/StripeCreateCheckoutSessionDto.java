package com.server.stripe.dto.checkout.create.request;

import com.server.databases.mongodb.models.product.variation.ProductVariationModel.Option;

public record StripeCreateCheckoutSessionDto(
  String id, 
  String parentId, 
  int quantity, 
  long priceInCents, 
  String currency, 
  String variationName, 
  Option option, 
  String collection, 
  long createdAt, 
  long updatedAt
){}

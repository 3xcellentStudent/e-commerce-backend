package com.server.common.api.exceptions.validation.cart;

import java.util.List;

import com.server.common.models.stripe.checkout.validation.cart.CartValidationErrorEntityDto;

public class CartValidationException extends RuntimeException {

  private final List<CartValidationErrorEntityDto> conflicts;

  public CartValidationException(List<CartValidationErrorEntityDto> conflicts) {
    super("Some items in your cart are out of stock or unavailable.");
    this.conflicts = conflicts;
  }

  public List<CartValidationErrorEntityDto> getConflicts() {
    return conflicts;
  }

}
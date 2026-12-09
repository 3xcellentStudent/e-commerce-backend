package com.server.stripe.services.coordinator;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.server.common.dto.stripe.orders.OrdersFindOneAndModifyDto;
import com.server.common.types.stripe.orders.OrdersProcessingType;
import com.server.common.types.stripe.orders.OrdersStatusesType;
import com.server.databases.mongodb.models.orders.OrderModel;
import com.server.databases.mongodb.models.product.variation.ProductVariationModel;
import com.server.databases.mongodb.services.orders.OrdersService;
import com.server.databases.mongodb.services.product.variation.ProductVariationService;
import com.server.stripe.dto.checkout.create.client.CheckoutCreateSessionClientRequestDto;
import com.server.stripe.dto.checkout.expired.StripeCheckoutExpiredDto;
import com.server.stripe.dto.webhook.checkout.events.completed.object.StripeCheckoutCompletedDto;
import com.server.stripe.services.checkout.create.StripeCreateCheckoutSessionService;
import com.server.stripe.services.checkout.expired.StripeExpireCheckoutSessionService;
import com.server.stripe.services.coordinator.validator.MongoDbCartValidator;

@Service
public class CheckoutSessionCoordinator {

  @Autowired
  private StripeCreateCheckoutSessionService createSessionService;
  @Autowired
  private StripeExpireCheckoutSessionService expireSessionService;
  @Autowired
  private MongoDbCartValidator cartValidatorService;
  @Autowired
  private OrdersService ordersService;
  @Autowired
  private StripeExpireCheckoutSessionService expireCheckoutService;
  @Autowired
  private ProductVariationService productVariationService;

  private Logger logger = LoggerFactory.getLogger(CheckoutSessionCoordinator.class);

  @Transactional
  public ResponseEntity<Object> createSession(List<CheckoutCreateSessionClientRequestDto> cart){
    List<ProductVariationModel> validatedArray = cartValidatorService.validator(cart);

    ResponseEntity<StripeCheckoutCompletedDto> stripeResponse = createSessionService.create(cart, validatedArray);

    if(stripeResponse.getBody() == null && stripeResponse.getStatusCode().is2xxSuccessful()){
      return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
      .body("Unable to initiate the Stripe payment process. Please try again in a minute or contact customer support.");
    } else if(!stripeResponse.getStatusCode().is2xxSuccessful()){
      return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
      .body("Error occurred while requesting new checkout session in Stripe !");
    }
    
    productVariationService.bulkOpsInventoryUpdate(cart);
    
    StripeCheckoutCompletedDto sessionDto = stripeResponse.getBody();
    
    OrderModel orderDataDto = new OrderModel();
    orderDataDto.setCheckoutId(sessionDto.id());
    orderDataDto.setInvoiceId(sessionDto.invoice());
    orderDataDto.setStatus(OrdersStatusesType.valueOf(sessionDto.status().toUpperCase()).name());
    orderDataDto.setProcessingStatus(OrdersProcessingType.CREATED.name());
    orderDataDto.setProductList(cart);
    orderDataDto.setCreatedAt(sessionDto.created());
    orderDataDto.setExpiresAt(sessionDto.expiresAt());
      
    ordersService.create(orderDataDto);

    Map<String, Object> response = new HashMap<>();
    response.put("data", Map.of("clientSecret", sessionDto.clientSecret()));

    return ResponseEntity.ok(response);
  }

  public ResponseEntity<Object> updateExpiredSession(StripeCheckoutExpiredDto object){
    ResponseEntity<StripeCheckoutExpiredDto> stripeResponse = expireSessionService.getOne(object.id());

    if(!stripeResponse.getStatusCode().is2xxSuccessful()){
      return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
      .body("Something went wrong while processing Stripe retrieve expired session !");
    }

    OrdersFindOneAndModifyDto dto = new OrdersFindOneAndModifyDto(
      object.id(), 
      null, 
      OrdersStatusesType.valueOf(object.status().toUpperCase()).name(), 
      OrdersProcessingType.CANCELLED.name()
    );

    OrderModel updatedDoc = ordersService.updateOneById(dto, OrdersStatusesType.valueOf(object.status().toUpperCase()).name());

    return ResponseEntity.ok(updatedDoc);
  }

  // @Scheduled(fixedRate = 1800000)
  // public void scheduledUpdate(){
  //   try {
  //     List<OrderModel> matchedOrders = ordersService.getExpiredOrders();
  //     System.out.println("ORDERS:" + matchedOrders.size());
  
  //     if(matchedOrders.size() == 0){
  //       return;
  //     }
  
  //     List<StripeCheckoutExpiredDto> sessionsList = expireCheckoutService
  //     .getMulti(matchedOrders.stream().map(entity -> entity.getCheckoutId()).toList());
  
  //     ordersService.bulkUpdate(sessionsList);
  //   } catch(Exception error){
  //     logger.error("Failed to bulk update expired orders !", error);
  //   }
  // }
}

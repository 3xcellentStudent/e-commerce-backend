package com.server.stripe.services.coordinator.validator;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import com.server.common.api.exceptions.validation.cart.CartValidationException;
import com.server.common.models.stripe.checkout.validation.cart.CartValidationErrorEntityDto;
import com.server.common.types.stripe.checkout.validation.cart.CartValidationErrorType;
import com.server.databases.mongodb.models.product.variation.ProductVariationModel;
import com.server.stripe.dto.checkout.create.client.CheckoutCreateSessionClientRequestDto;

@Service
public class MongoDbCartValidator {

  @Value("${databases.mongodb.collections.products.variations}")
  private String variationsCollection;

  @Autowired
  private MongoTemplate mongoTemplate;

  public List<ProductVariationModel> validator(List<CheckoutCreateSessionClientRequestDto> cart){
    if (cart == null || cart.isEmpty()) {
      return List.of();
    }

    List<String> ids = cart.stream().map(item -> item.id()).distinct().toList();

    Query query = Query.query(Criteria.where("_id").in(ids));
    List<ProductVariationModel> foundDocs = mongoTemplate
    .find(query, ProductVariationModel.class, variationsCollection);

    Map<String, ProductVariationModel> mapDocsById = foundDocs.stream()
    .collect(Collectors.toMap(doc -> doc.getId(), doc -> doc));

    List<CartValidationErrorEntityDto> errorsArray = new ArrayList<>();
    List<ProductVariationModel> validProducts = new ArrayList<>();

    for(CheckoutCreateSessionClientRequestDto item : cart){

      ProductVariationModel databaseDoc = mapDocsById.get(item.id());

      if(databaseDoc == null){
        errorsArray.add(new CartValidationErrorEntityDto(
          item.id(), 
          item.quantity(), 
          0, 
          CartValidationErrorType.NOT_EXISTING
        ));
        continue;
      } else if(databaseDoc.getStockInfo().getAmountAvailable() == 0){
        errorsArray.add(new CartValidationErrorEntityDto(
          item.id(), 
          item.quantity(), 
          databaseDoc.getStockInfo().getAmountAvailable(), 
          CartValidationErrorType.OUT_OF_STOCK
        ));
      } else if(item.quantity() <= 0 || databaseDoc.getStockInfo().getAmountAvailable() < item.quantity()){
        errorsArray.add(new CartValidationErrorEntityDto(
          item.id(), 
          item.quantity(), 
          databaseDoc.getStockInfo().getAmountAvailable(), 
          CartValidationErrorType.WRONG_QUANTITY
        ));
      } else {
        validProducts.add(databaseDoc);
      }
    }

    if(!errorsArray.isEmpty()) {
      throw new CartValidationException(errorsArray);
    } else {
      return validProducts;
    }



    // List<ProductVariationModel> correctProducts = cart.stream().map((item) -> {
    //   Query query = Query.query(Criteria.where("_id").is(item.id()).and("stockInfo.amountAvailable").gte(item.quantity()));

    //   Update update = new Update();
    //   update.inc("stockInfo.amountAvailable", -item.quantity());
    //   update.inc("stockInfo.amountReserved", item.quantity());

    //   FindAndModifyOptions options = FindAndModifyOptions.options().returnNew(true);

    //   ProductVariationModel modifiedDoc = mongoTemplate.findAndModify(query, update, options, ProductVariationModel.class, variationsCollection);

    //   if(modifiedDoc == null){
    //     ProductVariationModel actualDoc = mongoTemplate.findById(item.id(), ProductVariationModel.class, variationsCollection);

    //     if(actualDoc == null){
    //       errorsArray.add(new CartValidationErrorEntityDto(
    //         item.id(), 
    //         item.quantity(), 
    //         0, 
    //         CartValidationErrorType.NOT_EXISTING
    //       ));
    //     } else if(actualDoc.getStockInfo().getAmountAvailable() == 0){
    //       errorsArray.add(new CartValidationErrorEntityDto(
    //         item.id(), 
    //         item.quantity(), 
    //         actualDoc.getStockInfo().getAmountAvailable(), 
    //         CartValidationErrorType.OUT_OF_STOCK
    //       ));
    //     } else {
    //       errorsArray.add(new CartValidationErrorEntityDto(
    //         item.id(), 
    //         item.quantity(), 
    //         actualDoc.getStockInfo().getAmountAvailable(), 
    //         CartValidationErrorType.WRONG_QUANTITY
    //       ));
    //     }

    //     return null;
    //   }

    //   return modifiedDoc;
    // }).filter(Objects::nonNull).toList();


    // if(!errorsArray.isEmpty()){
    //   throw new CartValidationException(errorsArray);
    // } else {
    //   return correctProducts;
    // }
  }

}

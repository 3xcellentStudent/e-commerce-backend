package com.server.databases.mongodb.services.product.parent;

import java.util.List;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import com.server.databases.mongodb.dto.main.UpdateOneByIdDto;
import com.server.databases.mongodb.dto.product.CreateNewProductDto;
import com.server.databases.mongodb.models.product.parent.ProductParentModel;
import com.server.databases.mongodb.models.product.parent.ProductParentModel.RatingSummary;
import com.server.databases.mongodb.models.product.variation.ProductVariationModel;
import com.server.databases.mongodb.services.MongoDbMainService;
import com.server.databases.mongodb.services.reviews.ReviewsService;

@Service
public class ProductParentService {

  @Value("${databases.mongodb.collections.products.main}")
  private String currentCollection;
  @Value("${databases.mongodb.collections.products.variations}")
  private String variationCollection;
  @Value("${databases.mongodb.collections.media}")
  private String mediaCollection;
  @Value("${databases.mongodb.collections.reviews}")
  private String reviewsCollection;

  @Autowired
  private MongoTemplate mongoTemplate;
  @Autowired
  private ReviewsService reviewsService;
  @Autowired
  private MongoDbMainService mainService;

  public ProductParentModel createOne(CreateNewProductDto body){
    ProductParentModel dto = new ProductParentModel(body);

    // dto.setMediaContent(body.mediaContent());

    ProductParentModel insertedDocument = mongoTemplate.insert(dto, currentCollection);
    
    return insertedDocument;
  }

  public List<ProductParentModel> findManyCascadeById(List<String> id){
    Query query = Query.query(Criteria.where("_id").in(id));

    List<ProductParentModel> docsList = mongoTemplate.find(query, ProductParentModel.class, currentCollection);
    
    List<ProductParentModel> filteredDocsList = docsList.stream()
    .map(entity -> addEntitiesToOneProductObject(entity)).filter(Objects::nonNull).toList();

    return filteredDocsList;
  }

  // @Transactional
  // public ResponseEntity<Object> deleteCascadeById(List<String> ids){
  //   List<ReviewsModel> deletedReviews = mongoTemplate
  //   .findAllAndRemove(Query.query(Criteria.where("parentId").in(ids)), ReviewsModel.class, reviewsCollection);
    
  //   List<ProductVariationModel> deletedProductVariations = mongoTemplate
  //   .findAllAndRemove(Query.query(Criteria.where("parentId").in(ids)), ProductVariationModel.class, variationCollection);

  //   List<ProductParentModel> deletedProducts = mongoTemplate
  //   .findAllAndRemove(Query.query(Criteria.where("_id").in(ids)), ProductParentModel.class, currentCollection);

  //   Map<String, Object> responseBody = new HashMap<>();
  //   responseBody.put("products", deletedProducts);
  //   responseBody.put("reviews", deletedReviews);
  //   responseBody.put("productVariations", deletedProductVariations);

  //   return ResponseEntity.ok(responseBody);
  // }

  private ProductParentModel addEntitiesToOneProductObject(ProductParentModel product){
    Query query = Query.query(Criteria.where("parentId").in(product.getId()));

    List<ProductVariationModel> variationEntities = mongoTemplate
    .find(query, ProductVariationModel.class, variationCollection);

    product.setVariations(variationEntities);
    return product;
  }

  public  ProductParentModel updateRatingSummaryByParentId(String parentId){
    RatingSummary newRatingSummary = reviewsService.getAverageRatingByParentId(parentId);

    UpdateOneByIdDto updateOneByIdDto = new UpdateOneByIdDto(parentId, "ratingSummary", newRatingSummary);

    ProductParentModel modifiedDoc = mainService
    .updateOneById(updateOneByIdDto, ProductParentModel.class, currentCollection);

    return modifiedDoc;
  }

}

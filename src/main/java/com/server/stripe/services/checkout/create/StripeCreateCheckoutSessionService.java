package com.server.stripe.services.checkout.create;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import com.server.databases.mongodb.models.product.variation.ProductVariationModel;
import com.server.stripe.dto.checkout.create.client.CheckoutCreateSessionClientRequestDto;
import com.server.stripe.dto.webhook.checkout.events.completed.object.StripeCheckoutCompletedDto;

@Service
public class StripeCreateCheckoutSessionService {
  @Value("${stripe.routes.checkout.create_session}")
  private String stripeCreateCheckoutEndpoint;
  @Value("${stripe.routes.checkout.return_url}")
  private String stripeCheckoutReturnUrl;
  @Value("${stripe.token.secret}")
  private String tokenSecret;
  @Value("${stripe.api.version}")
  private String stripeApiVersion;

  private final RestClient restClient;

  public StripeCreateCheckoutSessionService(){
    HttpClient httpClient = HttpClient.newBuilder()
    .connectTimeout(Duration.ofSeconds(2))
    .build();

    JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
    requestFactory.setReadTimeout(Duration.ofSeconds(5));

    this.restClient = RestClient.builder()
    .requestFactory(requestFactory)
    .build();
  }
  
  public ResponseEntity<StripeCheckoutCompletedDto> create(
    List<CheckoutCreateSessionClientRequestDto> cart, 
    List<ProductVariationModel> validatedArray
  ){
    String stringRequestBody = createRequest(cart, validatedArray);

    ResponseEntity<StripeCheckoutCompletedDto> response = sendRequest(stringRequestBody);

    return response;
  }

  private String createRequest(
    List<CheckoutCreateSessionClientRequestDto> cart,
    List<ProductVariationModel> validatedArray
  ){
    StringBuilder requestBody = new StringBuilder();
    
    Instant expireTime = Instant.now().plus(30, ChronoUnit.MINUTES);
    
    requestBody.append("payment_method_types[]=card");
    requestBody.append("&mode=payment");
    requestBody.append("&ui_mode=embedded");
    requestBody.append("&invoice_creation[enabled]=true");
    requestBody.append("&shipping_address_collection[allowed_countries][]=CA");
    // requestBody.append("&return_url=").append(URI.create(stripeCheckoutReturnUrl));
    // requestBody.append("&expires_at=").append(expireTime.getEpochSecond());
    requestBody.append("&return_url=" + URLEncoder.encode(stripeCheckoutReturnUrl, StandardCharsets.UTF_8));
    requestBody.append("&expires_at=" + expireTime.getEpochSecond());
    
    for(int i = 0; i < validatedArray.size(); i++){
      ProductVariationModel entity = validatedArray.get(i);
      CheckoutCreateSessionClientRequestDto cartEntity = cart.get(i);

      requestBody.append("&line_items[" + i + "][price_data][currency]=" + URLEncoder.encode(entity.getStockInfo().getCurrency(), StandardCharsets.UTF_8));
      requestBody.append("&line_items[" + i + "][price_data][product_data][name]=" + URLEncoder.encode(entity.getProductName(), StandardCharsets.UTF_8));
      requestBody.append("&line_items[" + i + "][price_data][unit_amount]=" + entity.getStockInfo().getPriceInCents());
      requestBody.append("&line_items[" + i + "][quantity]=" + cartEntity.quantity());
    }

    return requestBody.toString();
  }

  private ResponseEntity<StripeCheckoutCompletedDto> sendRequest(String body){
    return restClient.post()
    .uri(stripeCreateCheckoutEndpoint)
    .header("Authorization", "Bearer " + tokenSecret)
    .header("Stripe-Version", stripeApiVersion)
    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
    .body(body)
    .retrieve()
    .toEntity(StripeCheckoutCompletedDto.class);
  }

}

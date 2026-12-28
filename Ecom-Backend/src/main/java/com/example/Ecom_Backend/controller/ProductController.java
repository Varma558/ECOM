package com.example.Ecom_Backend.controller;

import com.example.Ecom_Backend.dto.ProductResponse;
import com.example.Ecom_Backend.model.Product;
import com.example.Ecom_Backend.service.ProductService;
import lombok.AllArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.ETag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.stereotype.Repository;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Enumeration;
import java.util.HexFormat;
import java.util.List;


@RestController
@RequestMapping("/api")
public class ProductController {
    @Autowired
    private ProductService service;
//    @Autowired
    @RequestMapping()
    public String greet(){
        return "Hello Varma";
    }
    @GetMapping("/products")
    public ResponseEntity<List<ProductResponse>> getAllProducts(){
        return new ResponseEntity<>(service.getAllProducts(), HttpStatus.OK);
    }
    @GetMapping("/product/{id}")
    public ResponseEntity<ProductResponse> getProductById(@PathVariable int id){

        ProductResponse product = service.getProductById(id);
        if(product != null)
            return new ResponseEntity<>(product,HttpStatus.OK);
        else
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
    }
    @PostMapping("/product")
    public ResponseEntity<ProductResponse> addProduct(@RequestPart Product product,
                                                      @RequestPart MultipartFile imageFile) throws IOException {
        ProductResponse saved = service.addProduct(product, imageFile);
        return new ResponseEntity<>(saved, HttpStatus.CREATED);
    }
    @GetMapping("/product/{productId}/image")
    public ResponseEntity<byte[]> getImageByProductId(@PathVariable int productId,
                                                      ServletWebRequest request) {
        Product product = service.getProductImage(productId);
        if (product == null || product.getImageData() == null || product.getImageData().length == 0) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        byte[] imageData = product.getImageData();
        String etag = computeStrongSha256Etag(imageData);

        if (isNotModified(request, etag)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED)
                    .cacheControl(CacheControl.noCache())
                    .eTag(etag)
                    .build();
        }

        MediaType mediaType = (product.getImageType() != null && !product.getImageType().isBlank())
                ? MediaType.valueOf(product.getImageType())
                : MediaType.IMAGE_PNG;

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noCache())
                .eTag(etag)
                .contentType(mediaType)
                .body(imageData);
    }

    private static boolean isNotModified(ServletWebRequest request, String etag) {
        if (request.checkNotModified(etag)) {
            return true;
        }
        // Spring's ServletWebRequest skips If-None-Match: * on safe (GET) methods;
        // honor RFC 9110 §13.1.2 wildcard matching when an image representation exists.
        Enumeration<String> headers = request.getRequest().getHeaders(HttpHeaders.IF_NONE_MATCH);
        while (headers.hasMoreElements()) {
            for (ETag candidate : ETag.parse(headers.nextElement())) {
                if (candidate.isWildcard()) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String computeStrongSha256Etag(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            return "\"" + HexFormat.of().formatHex(digest) + "\"";
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 digest algorithm unavailable", ex);
        }
    }

    @PutMapping("product/{id}")
    public ResponseEntity<String> updateProduct(@PathVariable int id,@RequestPart Product product,
                                                @RequestPart MultipartFile imageFile) throws IOException {
        Product prd = service.updateProduct(id,product,imageFile);
        if(prd != null){
            return new ResponseEntity<>("Updated",HttpStatus.OK);
        }
        else{
            return new ResponseEntity<>("Product Not Updated",HttpStatus.BAD_REQUEST);
        }
    }
    @DeleteMapping("product/{id}")
    public ResponseEntity<String> deleteProductById(@PathVariable int id){
        if(service.existsById(id)) {
            service.deleteProductById(id);
            return new ResponseEntity<>("Deleted",HttpStatus.OK);
        }else{
            return new ResponseEntity<>("Product not found",HttpStatus.NOT_FOUND);
        }
    }

    @GetMapping("/products/search")
    public ResponseEntity<List<ProductResponse>> searchProducts(@RequestParam(required = false, defaultValue = "") String keyword){
        List<ProductResponse> products = service.searchProducts(keyword);
        return new ResponseEntity<>(products, HttpStatus.OK);
    }
}

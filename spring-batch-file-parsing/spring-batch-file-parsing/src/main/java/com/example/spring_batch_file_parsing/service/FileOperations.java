package com.example.spring_batch_file_parsing.service;

import com.example.spring_batch_file_parsing.model.FileOperationsResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public interface FileOperations {
    CompletableFuture<ResponseEntity<?>> save(MultipartFile file);
    List<String> getIds();
    CompletableFuture<Map<String, byte[]>> retrieveFile(String fileId);
}

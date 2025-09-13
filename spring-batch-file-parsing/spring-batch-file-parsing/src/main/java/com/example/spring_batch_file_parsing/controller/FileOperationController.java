package com.example.spring_batch_file_parsing.controller;

import com.example.spring_batch_file_parsing.model.ErrorResponse;
import com.example.spring_batch_file_parsing.model.FileOperationsResponse;
import com.example.spring_batch_file_parsing.service.FileOperationsImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

@RestController
@RequestMapping("/API")
public class FileOperationController {

    private static final Logger log = LoggerFactory.getLogger(FileOperationController.class);
    private final FileOperationsImpl fileOperations;

    public FileOperationController(FileOperationsImpl fileOperations) {
        this.fileOperations = fileOperations;
    }

    @PostMapping("/upload")
    public CompletableFuture<ResponseEntity<?>> uploadFile(@RequestParam("file")MultipartFile file){
        return fileOperations.save(file);
    }

    //in case of forgotten Ids, retrieve it using this endpoint
    @GetMapping("/getIds")
    public ResponseEntity<List<String>> getFileIds(){
        return ResponseEntity.ok(fileOperations.getIds());
    }


    @GetMapping("/download")
    public CompletableFuture<ResponseEntity<?>> downloadFile(@RequestParam String fileId) {
        try {
            CompletableFuture<Map<String,byte[]>> futureMap = fileOperations.retrieveFile(fileId);
            var fileMap = futureMap.get();
            log.info("fileMap: {}",fileMap);
            if (fileMap.isEmpty()){
                log.info(">> FileMap is still empty!! ");
                return CompletableFuture.completedFuture(new ResponseEntity<>(HttpStatusCode.valueOf(423)));
            }else{
                log.info(">> FileMap is available!! ");
                byte[] fileBytes = fileMap.values().stream().toList().getFirst();
                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
                headers.setContentLength(fileBytes.length);
                headers.setContentDispositionFormData("attachment", fileMap.keySet().stream().toList().getFirst());
                return CompletableFuture.completedFuture(new ResponseEntity<>(fileBytes, headers, HttpStatus.OK));
            }
        } catch (Exception e){
//            ErrorResponse errorResponse = new ErrorResponse(e.getMessage());
            var responseEntity = ResponseEntity.badRequest()
                    .body(e.getMessage());
            return CompletableFuture.completedFuture(responseEntity);
        }
    }
    }

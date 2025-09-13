package com.example.spring_batch_file_parsing.service;

import com.example.spring_batch_file_parsing.model.*;
import com.example.spring_batch_file_parsing.repository.FileRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ServerErrorException;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

@Service
public class FileOperationsImpl implements FileOperations {

    private static final Logger log = LoggerFactory.getLogger(FileOperationsImpl.class);
    private static final Map<String, Map<String, byte[]>> inMemoryFileStore = new ConcurrentHashMap<>();

    @Value("${file.upload-dir}")
    private String uploadDir;

    @Autowired
    private JobLauncher jobLauncher;

    @Autowired
    private Job csvFileProcessingJob;

    @Autowired
    private Job txtFileProcessingJob;

    @Autowired
    FileRepository fileRepo;

    @Override
    @Async
    public CompletableFuture<ResponseEntity<?>> save(MultipartFile file) {
        try {
            File directory = new File(uploadDir);
            if (!directory.exists()) {
                var mkdir = directory.mkdirs();
                log.info(">> File directory not found... using mkdir success: {}", mkdir);
            }

            // Save the file to the file system
            Path filePath = Paths.get(uploadDir, file.getOriginalFilename());
            Files.write(filePath, file.getBytes());

            //Verify the file was saved
            if (Files.exists(filePath)) {
                log.info(">> File saved successfully at: {}", filePath.toAbsolutePath());
            } else {
                log.info(">> File save failed.");
            }
            var fileRecord = FileRecord.builder()
                    .name(file.getOriginalFilename())
                    .status(ProcessingStatus.PROCESSING).build();
            log.info("fileRecord: {}", fileRecord);
            fileRepo.save(fileRecord);

            // Run batch job asynchronously in a separate thread
            CompletableFuture.runAsync(() -> {
                try {
                    Thread.sleep(10000); // simulate long-running task
                    FileType fileType = getFileType(Objects.requireNonNull(file.getOriginalFilename()));
                    log.info("FileType: {}", fileType);
                    processFileJob(String.valueOf(filePath), fileType).run(); // assuming this returns Runnable
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    log.error("Batch job interrupted", e);
                } finally {
                    //reloading fileRecord for safety
                    log.info("Updating file status by... {}", fileRecord.getId());
                    FileRecord updatedRecord = fileRepo.findById(fileRecord.getId()).orElse(null);
                    if (updatedRecord != null) {
                        updatedRecord.setStatus(ProcessingStatus.FINISHED);
                        fileRepo.save(updatedRecord);
                        log.info("Successfully updated record: {}", updatedRecord.getId());
                    }
                }
            });

            //Save the file to an in memory hashmap
            byte[] content = file.getBytes();
            log.info(">> RandomUUID generated: {}", fileRecord.getId());
            inMemoryFileStore.put(String.valueOf(fileRecord.getId()), Map.of(addProcessedSuffix(Objects.requireNonNull(file.getOriginalFilename())), content));

            return CompletableFuture.completedFuture(ResponseEntity.ok(new FileOperationsResponse(fileRecord.getId().toString())));
        } catch (IOException ioException) {
            log.info("IOException happened: {}", ioException.getMessage());
            var responseEntity = ResponseEntity.badRequest()
                    .body(new ErrorResponse(ioException.getMessage()));
            return CompletableFuture.completedFuture(responseEntity);
        } catch (Exception e){
            log.info("Exception happened: {}", e.getMessage());
            var responseEntity = ResponseEntity.badRequest()
                            .body(new ErrorResponse(e.getMessage()));
            return CompletableFuture.completedFuture(responseEntity);
        }
    }

    private Runnable processFileJob(String filePath, FileType fileType) {
        return () -> {
            try {
                JobParameters jobParameters = new JobParametersBuilder()
                        .addString("filePath", filePath)
                        .addLong("timestamp", System.currentTimeMillis())
                        .toJobParameters();
                if(fileType.equals(FileType.CSV)){
                    jobLauncher.run(csvFileProcessingJob, jobParameters);
                }else if(fileType.equals(FileType.TXT)){
                    jobLauncher.run(txtFileProcessingJob, jobParameters);
                }
            } catch (Exception e) {
                log.error("Error happened while processing batch: {}", e.getMessage(), e.getCause());
            }
        };
    }

    @Override
    public List<String> getIds() {
        return fileRepo.findAll().stream().map(fileRecord ->
                fileRecord.getId().toString()).collect(Collectors.toList());
    }

    @Override
    @Async
    public CompletableFuture<Map<String, byte[]>> retrieveFile(String fileId) {
        var errorMsg = ">> retrieveFile didn't finished successfully";
        Optional<FileRecord> record = fileRepo.findById(UUID.fromString(fileId));
        if (record.isPresent()) {
            log.info("Successfully retrieved record: {}", record.get().getId());
            log.info("Current status {}", record.get().getStatus());
            if (record.get().getStatus().equals(ProcessingStatus.FINISHED)) {

                var fileMap = inMemoryFileStore.get(fileId);
                var fileName = fileMap.keySet().stream().toList().getFirst();
                Path filePath = Paths.get(uploadDir, fileName);
                try {
                    // Read all bytes from the file
                    byte[] fileBytes = Files.readAllBytes(filePath);
                    return CompletableFuture.completedFuture(Map.of(fileName, fileBytes));
                } catch (IOException e) {
                    System.err.println("Error reading file: " + e.getMessage());
                    throw new RuntimeException(e.getMessage());
                }
            }else{
                return CompletableFuture.completedFuture(Collections.emptyMap());
            }
        }else{
            errorMsg = ">>file doesn't exists";
        }

        log.info("{}", errorMsg);
       throw new RuntimeException(errorMsg);
    }


    public static String addProcessedSuffix(String filename) {
        int dotIndex = filename.lastIndexOf(".");
        if (dotIndex != -1) {
            return filename.substring(0, dotIndex) + "_processed" + filename.substring(dotIndex);
        } else {
            // No extension found
            return filename + "_processed";
        }
    }

    private FileType getFileType(String name) {
        if (name.toLowerCase().endsWith(".csv")) {
            return FileType.CSV;
        } else if (name.toLowerCase().endsWith(".txt")) {
            return FileType.TXT;
        } else {
            return FileType.UNKNOWN; // Unknown or unsupported file type
        }
    }

}

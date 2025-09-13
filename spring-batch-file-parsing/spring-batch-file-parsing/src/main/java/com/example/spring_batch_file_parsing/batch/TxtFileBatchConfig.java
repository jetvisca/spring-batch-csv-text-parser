package com.example.spring_batch_file_parsing.batch;

import org.springframework.batch.core.*;
import org.springframework.batch.core.configuration.annotation.*;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.support.RunIdIncrementer;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.*;
import org.springframework.batch.item.file.*;
import org.springframework.batch.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.batch.item.file.builder.FlatFileItemWriterBuilder;
import org.springframework.batch.item.file.mapping.*;
import org.springframework.batch.item.file.transform.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.core.io.*;
import org.springframework.transaction.PlatformTransactionManager;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableBatchProcessing
public class TxtFileBatchConfig {

    @Value("${file.upload-dir}")
    private String uploadDir;

    @Bean
    @StepScope
    public FlatFileItemReader<String[]> txtReader(@Value("#{jobParameters['filePath']}") String filePath) {
        return new FlatFileItemReaderBuilder<String[]>()
                .name("rowReader")
                .resource(new FileSystemResource(filePath))
                .linesToSkip(1) // skip header
                .lineTokenizer(new DelimitedLineTokenizer("\t"))
                .fieldSetMapper(fieldSet -> {
                    String[] row = new String[fieldSet.getFieldCount()];
                    for (int i = 0; i < fieldSet.getFieldCount(); i++) {
                        row[i] = fieldSet.readString(i);
                    }
                    return row;
                })
                .build();
    }

    @Bean
    public ItemProcessor<String[], String[]> txtProcessor() {
        return row -> {
            boolean hasEmail = false;
            for (String cell : row) {
                if (cell != null && cell.matches(".*@.*\\..*")) {
                    hasEmail = true;
                    break;
                }
            }
            String[] newRow = Arrays.copyOf(row, row.length + 1);
            newRow[row.length] = String.valueOf(hasEmail);
            return newRow;
        };
    }

    @Bean
    @StepScope
    public FlatFileItemWriter<String[]> txtWriter(@Value("#{jobParameters['filePath']}") String filePath) {
        String outputFileName = new File(filePath).getName().replace(".txt", "_processed.txt");
        Path outputPath = Paths.get(uploadDir, outputFileName);

        return new FlatFileItemWriterBuilder<String[]>()
                .name("rowWriter")
                .resource(new FileSystemResource(outputPath.toFile()))
                .lineAggregator(new DelimitedLineAggregator<String[]>() {{
                    setDelimiter("\t");
                    setFieldExtractor(item -> item);
                }})
                .headerCallback(writer -> writer.write("column1\tcolumn2\tcolumn3\thasEmail"))
                .build();
    }

    @Bean
    public Step txtFileStep(JobRepository jobRepository, PlatformTransactionManager transactionManager,
                      FlatFileItemReader<String[]> txtReader,
                      ItemProcessor<String[], String[]> txtProcessor,
                      ItemWriter<String[]> txtWriter) {
        return new StepBuilder("txtFileStep", jobRepository)
                .<String[], String[]>chunk(10, transactionManager)
                .reader(txtReader)
                .processor(txtProcessor)
                .writer(txtWriter)
                .build();
    }

    @Bean
    public Job txtFileProcessingJob(JobRepository jobRepository, Step txtFileStep) {
        return new JobBuilder("txtFileProcessingJob", jobRepository)
                .start(txtFileStep)
                .build();
    }
}

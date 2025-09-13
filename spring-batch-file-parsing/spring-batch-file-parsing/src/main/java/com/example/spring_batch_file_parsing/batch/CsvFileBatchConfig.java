package com.example.spring_batch_file_parsing.batch;

import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.configuration.annotation.EnableBatchProcessing;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.batch.item.ItemWriter;
import org.springframework.batch.item.file.FlatFileItemReader;
import org.springframework.batch.item.file.FlatFileItemWriter;
import org.springframework.batch.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.batch.item.file.builder.FlatFileItemWriterBuilder;
import org.springframework.batch.item.file.mapping.DefaultLineMapper;
import org.springframework.batch.item.file.transform.DelimitedLineTokenizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.transaction.PlatformTransactionManager;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableBatchProcessing
public class CsvFileBatchConfig {

    @Value("${file.upload-dir}")
    private String uploadDir;

    @Bean
    @StepScope
    public FlatFileItemReader<Map<String,String>> csvReader(@Value("#{jobParameters['filePath']}") String filePath){
        return new FlatFileItemReaderBuilder<Map<String,String>>()
                .name("genericCsvReader")
                .resource(new FileSystemResource(filePath))
                .linesToSkip(1) //header
                .lineMapper(new DefaultLineMapper<>() {{
                    setLineTokenizer(new DelimitedLineTokenizer() {{
                        setDelimiter(",");
                        setNames("column1", "column2", "column3"); // use generic names or parse dynamically
                    }});
                    setFieldSetMapper(fieldSet -> {
                        Map<String, String> map = new HashMap<>();
                        for (String name : fieldSet.getNames()) {
                            map.put(name, fieldSet.readString(name));
                        }
                        return map;
                    });
                }})
                .build();

    }

    @Bean
    public ItemProcessor<Map<String, String>, Map<String, String>> csvProcessor() {
        return item -> {
            boolean isEmail = item.values().stream()
                    .anyMatch(value -> value.matches("[^@]+@[^@]+\\.[^@]+"));
            item.put("isEmail", String.valueOf(isEmail));
            return item;
        };
    }


    @Bean
    @StepScope
    public FlatFileItemWriter<Map<String, String>> csvWriter(@Value("#{jobParameters['filePath']}") String filePath) {
        String outputFileName = new File(filePath).getName().replace(".csv", "_processed.csv");
        Path outputPath = Paths.get(uploadDir, outputFileName);

        return new FlatFileItemWriterBuilder<Map<String, String>>()
                .name("csvWriter")
                .resource(new FileSystemResource(outputPath.toFile()))
                .lineAggregator(item -> String.join(",", item.values()))
                .headerCallback(writer -> writer.write("column1,column2,column3,isEmail"))
                .build();
    }


    @Bean
    public Step csvFileStep(JobRepository jobRepository, PlatformTransactionManager transactionManager,
                         FlatFileItemReader<Map<String, String>> csvReader,
                         ItemProcessor<Map<String, String>, Map<String, String>> csvProcessor,
                         ItemWriter<Map<String, String>> csvWriter) {
        return new StepBuilder("csvFileStep", jobRepository)
                .<Map<String, String>, Map<String, String>>chunk(10, transactionManager)
                .reader(csvReader)
                .processor(csvProcessor)
                .writer(csvWriter)
                .build();
    }

    @Bean
    public Job csvFileProcessingJob(JobRepository jobRepository, Step csvFileStep) {
        return new JobBuilder("csvFileProcessingJob", jobRepository)
                .start(csvFileStep)
                .build();
    }


}

package com.example.spring_batch_file_parsing.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;


@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
@Setter
@Entity

public class FileRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    UUID id;
    String name;
    @Enumerated(EnumType.STRING)
    ProcessingStatus status;
    @Version
    private Long version;

}

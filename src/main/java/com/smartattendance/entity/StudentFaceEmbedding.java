
package com.smartattendance.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
    name = "student_face_embeddings",
    indexes = {
        @Index(
            name = "idx_student_face_embeddings_student",
            columnList = "student_id"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StudentFaceEmbedding extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @Column(nullable = false, columnDefinition = "BLOB")
    private byte[] embedding;

    @Column(nullable = false, length = 100)
    private String modelVersion;
}

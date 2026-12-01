
package com.smartattendance.repository;

import com.smartattendance.entity.StudentFaceEmbedding;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentFaceEmbeddingRepository
        extends JpaRepository<StudentFaceEmbedding, Long> {

    List<StudentFaceEmbedding> findAllByStudent_IdOrderByCreatedAtAsc(
            Long studentId
    );

    long countByStudent_Id(Long studentId);

    void deleteAllByStudent_Id(Long studentId);
}

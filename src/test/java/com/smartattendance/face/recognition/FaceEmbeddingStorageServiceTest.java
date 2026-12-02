
package com.smartattendance.face.recognition;

import com.face.recognition.FaceEmbeddingStorageService;
import com.smartattendance.entity.Student;
import com.smartattendance.repository.StudentFaceEmbeddingRepository;
import com.smartattendance.repository.StudentRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class FaceEmbeddingStorageServiceTest {

    @Autowired
    private FaceEmbeddingStorageService storageService;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private StudentFaceEmbeddingRepository embeddingRepository;

    @Test
    void shouldSaveAndRetrieveEmbeddingFromDatabase() {

        // Find a student who can accept another embedding.
        Student student = studentRepository.findAll()
                .stream()
                .filter(s ->
                        embeddingRepository.countByStudent_Id(s.getId()) < 10
                )
                .findFirst()
                .orElseThrow(() ->
                        new IllegalStateException(
                                "No student available for another face embedding."
                        )
                );

        Long studentId = student.getId();

        // Record existing embeddings before saving.
        List<float[]> existing =
                storageService.getEmbeddings(studentId);

        int initialCount = existing.size();

        // Generate a normalized 512-dimensional embedding.
        float[] original = new float[512];

        double norm = 0.0;

        for (int i = 0; i < original.length; i++) {
            original[i] = (float) Math.sin(i * 0.1);
            norm += original[i] * original[i];
        }

        norm = Math.sqrt(norm);

        for (int i = 0; i < original.length; i++) {
            original[i] /= (float) norm;
        }

        // Save the embedding.
        storageService.saveEmbedding(studentId, original);

        // Retrieve all embeddings for this student.
        List<float[]> retrieved =
                storageService.getEmbeddings(studentId);

        // Exactly one embedding should have been added.
        assertEquals(initialCount + 1, retrieved.size());

        // Verify the newly added embedding.
        float[] savedEmbedding =
                retrieved.get(retrieved.size() - 1);

        assertEquals(512, savedEmbedding.length);

        for (int i = 0; i < 512; i++) {
            assertEquals(original[i], savedEmbedding[i], 0.0f);
        }
    }
}

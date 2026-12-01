
package com.smartattendance.face.recognition;

import com.face.recognition.FaceEmbeddingStorageService;
import com.smartattendance.entity.Student;
import com.smartattendance.repository.StudentRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class FaceEmbeddingStorageServiceTest {

    @Autowired
    private FaceEmbeddingStorageService storageService;

    @Autowired
    private StudentRepository studentRepository;

    @Test
    void shouldSaveAndRetrieveEmbeddingFromDatabase() {

        Student student = studentRepository.findAll()
                .stream()
                .findFirst()
                .orElseThrow(() ->
                        new IllegalStateException("No students found.")
                );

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

        storageService.saveEmbedding(student.getId(), original);

        List<float[]> retrieved =
                storageService.getEmbeddings(student.getId());

        assertEquals(1, retrieved.size());
        assertEquals(512, retrieved.get(0).length);

        for (int i = 0; i < 512; i++) {
            assertEquals(original[i], retrieved.get(0)[i], 0.0f);
        }
    }
}

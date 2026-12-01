package com.face.recognition;

import com.face.recognition.FaceEmbeddingCodec;
import com.smartattendance.entity.Student;
import com.smartattendance.entity.StudentFaceEmbedding;
import com.smartattendance.repository.StudentFaceEmbeddingRepository;
import com.smartattendance.repository.StudentRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class FaceEmbeddingStorageService {

    private static final int MAX_EMBEDDINGS_PER_STUDENT = 10;

    private final StudentRepository studentRepository;
    private final StudentFaceEmbeddingRepository embeddingRepository;
    private final FaceEmbeddingCodec embeddingCodec;

    @Transactional
    public void saveEmbedding(Long studentId, float[] embedding) {

        Student student = findStudent(studentId);

        long existingCount =
                embeddingRepository.countByStudent_Id(studentId);

        if (existingCount >= MAX_EMBEDDINGS_PER_STUDENT) {
            throw new IllegalStateException(
                    "Maximum of 10 face embeddings already registered."
            );
        }

        StudentFaceEmbedding entity = StudentFaceEmbedding.builder()
                .student(student)
                .embedding(embeddingCodec.encode(embedding))
                .modelVersion(ArcFaceEmbeddingService.MODEL_VERSION)
                .build();

        embeddingRepository.save(entity);
    }

    @Transactional(readOnly = true)
    public List<float[]> getEmbeddings(Long studentId) {

        findStudent(studentId);

        return embeddingRepository
                .findAllByStudent_IdOrderByCreatedAtAsc(studentId)
                .stream()
                .map(entity -> embeddingCodec.decode(entity.getEmbedding()))
                .toList();
    }

    @Transactional
    public void replaceEmbeddings(Long studentId, float[] newEmbedding) {

        Student student = findStudent(studentId);

        byte[] encodedEmbedding = embeddingCodec.encode(newEmbedding);

        embeddingRepository.deleteAllByStudent_Id(studentId);

        StudentFaceEmbedding entity = StudentFaceEmbedding.builder()
                .student(student)
                .embedding(encodedEmbedding)
                .modelVersion(ArcFaceEmbeddingService.MODEL_VERSION)
                .build();

        embeddingRepository.save(entity);
    }

    @Transactional(readOnly = true)
    public Map<String, List<float[]>> getAllEmbeddings() {

        Map<String, List<float[]>> allEmbeddings = new LinkedHashMap<>();

        embeddingRepository.findAll().forEach(entity -> {

            String registrationNumber =
                    entity.getStudent().getRegistrationNumber();

            float[] embedding =
                    embeddingCodec.decode(entity.getEmbedding());

            allEmbeddings
                    .computeIfAbsent(
                            registrationNumber,
                            key -> new ArrayList<>()
                    )
                    .add(embedding);
        });

        return allEmbeddings;
    }

    private Student findStudent(Long studentId) {

        if (studentId == null) {
            throw new IllegalArgumentException(
                    "Student ID is required."
            );
        }

        return studentRepository.findById(studentId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Student not found: " + studentId
                ));
    }
}

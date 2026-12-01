
package com.smartattendance.service.impl;

import ai.onnxruntime.OrtException;

import com.face.detection.FaceDetection;
import com.face.detection.ScrfdFaceDetector;
import com.face.recognition.ArcFaceEmbeddingService;
import com.face.recognition.FaceEmbeddingStorageService;
import com.smartattendance.entity.Student;
import com.smartattendance.repository.StudentRepository;
import com.smartattendance.service.FaceRecognitionService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.MatOfByte;
import org.opencv.core.MatOfDouble;
import org.opencv.imgcodecs.Imgcodecs;
import org.opencv.imgproc.Imgproc;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class FaceRecognitionServiceImpl implements FaceRecognitionService {

    private static final Pattern STUDENT_ID_PATTERN =
            Pattern.compile("[A-Za-z0-9_-]{1,64}");

    private static final long MAX_IMAGE_SIZE = 5L * 1024 * 1024;

    private static final int MAX_IMAGE_DIMENSION = 1600;

    private static final float MIN_DETECTION_CONFIDENCE = 0.50f;

    private static final float MIN_FACE_SIZE = 80.0f;

    private static final double MIN_BRIGHTNESS = 35.0;
    private static final double MAX_BRIGHTNESS = 235.0;

    private static final double MIN_BLUR_SCORE = 45.0;

    private static final double RECOGNITION_THRESHOLD = 0.60;

    private static final double AMBIGUITY_MARGIN = 0.02;

    private final ScrfdFaceDetector faceDetector;
    private final ArcFaceEmbeddingService embeddingService;
    private final FaceEmbeddingStorageService embeddingStorageService;
    private final StudentRepository studentRepository;

    private record FaceInput(
            Mat image,
            FaceDetection detection
    ) {
    }

    private record MatchResult(
            String registrationNumber,
            double similarity
    ) {
    }

    // =====================================================
    // REGISTER FACE
    // =====================================================

    @Override
    public boolean registerFace(
            String registrationNumber,
            MultipartFile image
    ) {

        String studentId = normalizeStudentId(registrationNumber);

        Student student = findStudent(studentId);

        if (Boolean.TRUE.equals(student.getFaceRegistered())
                || !embeddingStorageService
                        .getEmbeddings(student.getId()).isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Face is already registered for this student."
            );
        }

        FaceInput faceInput = decodeAndDetect(image);

        try {

            float[] embedding = generateEmbedding(faceInput);

            embeddingStorageService.saveEmbedding(
                    student.getId(),
                    embedding
            );

            log.info(
                    "Face registered successfully for student {}.",
                    studentId
            );

            return true;

        } catch (IllegalStateException ex) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    ex.getMessage()
            );

        } finally {
            faceInput.image().release();
        }
    }

    // =====================================================
    // RECOGNIZE FACE
    // =====================================================

    @Override
    public String recognizeFace(MultipartFile image) {

        FaceInput faceInput = decodeAndDetect(image);

        try {

            float[] uploadedEmbedding = generateEmbedding(faceInput);

            Map<String, List<float[]>> registeredEmbeddings =
                    embeddingStorageService.getAllEmbeddings();

            if (registeredEmbeddings.isEmpty()) {

                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "No registered faces are available."
                );
            }

            List<MatchResult> matches = registeredEmbeddings.entrySet()
                    .stream()
                    .map(entry -> {

                        double bestSimilarity = entry.getValue()
                                .stream()
                                .mapToDouble(stored ->
                                        cosineSimilarity(
                                                uploadedEmbedding,
                                                stored
                                        )
                                )
                                .max()
                                .orElse(-1.0);

                        return new MatchResult(
                                entry.getKey(),
                                bestSimilarity
                        );
                    })
                    .sorted(
                            Comparator.comparingDouble(
                                    MatchResult::similarity
                            ).reversed()
                    )
                    .toList();

            MatchResult bestMatch = matches.get(0);

            double secondBestSimilarity =
                    matches.size() > 1
                            ? matches.get(1).similarity()
                            : -1.0;

            if (bestMatch.similarity() < RECOGNITION_THRESHOLD) {

                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Face could not be recognized."
                );
            }

            if (bestMatch.similarity() - secondBestSimilarity
                    < AMBIGUITY_MARGIN) {

                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Face recognition result is ambiguous."
                );
            }

            log.info(
                    "Face recognized for student {} with similarity {}.",
                    bestMatch.registrationNumber(),
                    bestMatch.similarity()
            );

            return bestMatch.registrationNumber();

        } finally {
            faceInput.image().release();
        }
    }

    // =====================================================
    // REPLACE FACE
    // =====================================================

    @Override
    public boolean replaceFace(
            String registrationNumber,
            MultipartFile image
    ) {

        String studentId = normalizeStudentId(registrationNumber);

        Student student = findStudent(studentId);

        List<float[]> existingEmbeddings =
                embeddingStorageService.getEmbeddings(student.getId());

        if (existingEmbeddings.isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "No existing face registration was found."
            );
        }

        FaceInput faceInput = decodeAndDetect(image);

        try {

            float[] newEmbedding = generateEmbedding(faceInput);

            embeddingStorageService.replaceEmbeddings(
                    student.getId(),
                    newEmbedding
            );

            log.info(
                    "Face replaced successfully for student {}.",
                    studentId
            );

            return true;

        } finally {
            faceInput.image().release();
        }
    }

    // =====================================================
    // IMAGE DECODING AND FACE DETECTION
    // =====================================================

    private FaceInput decodeAndDetect(MultipartFile image) {

        validateImage(image);

        MatOfByte imageBytes = null;
        Mat decodedImage = null;

        try {

            imageBytes = new MatOfByte(image.getBytes());

            decodedImage = Imgcodecs.imdecode(
                    imageBytes,
                    Imgcodecs.IMREAD_COLOR
            );

            if (decodedImage.empty()) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid or unsupported image file."
                );
            }

            if (decodedImage.cols() > MAX_IMAGE_DIMENSION
                    || decodedImage.rows() > MAX_IMAGE_DIMENSION) {

                throw new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "Image dimensions must not exceed 1600 pixels."
                );
            }

            List<FaceDetection> detections =
                    faceDetector.detect(decodedImage);

            if (detections.isEmpty()) {

                throw new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "No face was detected in the image."
                );
            }

            if (detections.size() > 1) {

                throw new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "Multiple faces detected. Use an image containing one face."
                );
            }

            FaceDetection detection = detections.get(0);

            validateFaceQuality(decodedImage, detection);

            Mat resultImage = decodedImage;
            decodedImage = null;

            return new FaceInput(resultImage, detection);

        } catch (ResponseStatusException ex) {

            throw ex;

        } catch (OrtException ex) {

            log.error("SCRFD face detection failed.", ex);

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Face detection failed."
            );

        } catch (IOException ex) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unable to read uploaded image."
            );

        } finally {

            if (imageBytes != null) {
                imageBytes.release();
            }

            if (decodedImage != null) {
                decodedImage.release();
            }
        }
    }

    // =====================================================
    // FACE QUALITY VALIDATION
    // =====================================================

    private void validateFaceQuality(
            Mat image,
            FaceDetection detection
    ) {

        if (detection.confidence() < MIN_DETECTION_CONFIDENCE) {

            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "Face detection confidence is too low."
            );
        }

        if (detection.width() < MIN_FACE_SIZE
                || detection.height() < MIN_FACE_SIZE) {

            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "Face is too small."
            );
        }

        Mat gray = new Mat();
        Mat laplacian = new Mat();
        MatOfDouble mean = new MatOfDouble();
        MatOfDouble standardDeviation = new MatOfDouble();

        try {

            Imgproc.cvtColor(
                    image,
                    gray,
                    Imgproc.COLOR_BGR2GRAY
            );

            double brightness = Core.mean(gray).val[0];

            if (brightness < MIN_BRIGHTNESS) {

                throw new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "Image is too dark."
                );
            }

            if (brightness > MAX_BRIGHTNESS) {

                throw new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "Image is too bright."
                );
            }

            Imgproc.Laplacian(
                    gray,
                    laplacian,
                    CvType.CV_64F
            );

            Core.meanStdDev(
                    laplacian,
                    mean,
                    standardDeviation
            );

            double blurScore =
                    Math.pow(standardDeviation.get(0, 0)[0], 2);

            if (blurScore < MIN_BLUR_SCORE) {

                throw new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "Image is blurry. Please upload a clearer image."
                );
            }

        } finally {

            gray.release();
            laplacian.release();
            mean.release();
            standardDeviation.release();
        }
    }

    // =====================================================
    // EMBEDDING GENERATION
    // =====================================================

    private float[] generateEmbedding(FaceInput faceInput) {

        try {

            float[] embedding = embeddingService.generateEmbedding(
                    faceInput.image(),
                    faceInput.detection()
            );

            if (embedding == null || embedding.length != 512) {

                throw new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "Invalid face embedding generated."
                );
            }

            return embedding;

        } catch (OrtException ex) {

            log.error("ArcFace embedding generation failed.", ex);

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Face embedding generation failed."
            );
        }
    }

    // =====================================================
    // COSINE SIMILARITY
    // =====================================================

    private double cosineSimilarity(
            float[] first,
            float[] second
    ) {

        if (first == null
                || second == null
                || first.length != 512
                || second.length != 512) {

            return -1.0;
        }

        double dotProduct = 0.0;
        double firstNorm = 0.0;
        double secondNorm = 0.0;

        for (int i = 0; i < first.length; i++) {

            if (!Float.isFinite(first[i])
                    || !Float.isFinite(second[i])) {

                return -1.0;
            }

            dotProduct += (double) first[i] * second[i];

            firstNorm += (double) first[i] * first[i];

            secondNorm += (double) second[i] * second[i];
        }

        if (firstNorm <= 0.0 || secondNorm <= 0.0) {
            return -1.0;
        }

        return dotProduct /
                (Math.sqrt(firstNorm) * Math.sqrt(secondNorm));
    }

    // =====================================================
    // STUDENT LOOKUP
    // =====================================================

    private Student findStudent(String registrationNumber) {

        return studentRepository
                .findByRegistrationNumber(registrationNumber)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Student not found."
                ));
    }

    // =====================================================
    // REGISTRATION NUMBER VALIDATION
    // =====================================================

    private String normalizeStudentId(String registrationNumber) {

        if (registrationNumber == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Student registration number is required."
            );
        }

        String studentId = registrationNumber.trim();

        if (!STUDENT_ID_PATTERN.matcher(studentId).matches()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid student registration number."
            );
        }

        return studentId;
    }

    // =====================================================
    // IMAGE VALIDATION
    // =====================================================

    private void validateImage(MultipartFile image) {

        if (image == null || image.isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Image file is required."
            );
        }

        if (image.getSize() > MAX_IMAGE_SIZE) {

            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "Image must not exceed 5 MB."
            );
        }

        String contentType = image.getContentType();

        if (contentType == null
                || (!MediaType.IMAGE_JPEG_VALUE.equalsIgnoreCase(contentType)
                && !MediaType.IMAGE_PNG_VALUE.equalsIgnoreCase(contentType))) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only JPEG and PNG images are supported."
            );
        }
    }
}

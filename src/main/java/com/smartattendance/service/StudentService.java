package com.smartattendance.service;

import com.smartattendance.dto.request.StudentRequest;
import com.smartattendance.dto.response.StudentResponse;

import java.util.List;

import org.springframework.web.multipart.MultipartFile;

public interface StudentService {

    StudentResponse createStudent(StudentRequest request);

    List<StudentResponse> getAllStudents();

    StudentResponse getStudentById(Long id);

    StudentResponse getMyProfile(String email);

    StudentResponse updateStudent(Long id, StudentRequest request);

    void deleteStudent(Long id);

    boolean registerFace(Long studentId, MultipartFile image);

    boolean uploadProfilePicture(Long studentId, MultipartFile image);

    boolean replaceFace(Long studentId, MultipartFile image);

}

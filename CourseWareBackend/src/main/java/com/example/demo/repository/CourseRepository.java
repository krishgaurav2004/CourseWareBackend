// src/main/java/com/example/courseware/repository/CourseRepository.java
package com.example.demo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import com.example.demo.entity.Course;
import com.example.demo.entity.User;
import com.example.demo.entity.CourseStatus;

public interface CourseRepository extends JpaRepository<Course, Long> {
    List<Course> findByTeacher(User teacher);
    List<Course> findByStatus(CourseStatus status);
}

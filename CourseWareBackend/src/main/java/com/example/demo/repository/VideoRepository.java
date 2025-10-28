// VideoRepository.java
package com.example.demo.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import com.example.demo.entity.Video;
import java.util.List;
public interface VideoRepository extends JpaRepository<Video, Long> {
    List<Video> findByChapterId(Long chapterId);
}

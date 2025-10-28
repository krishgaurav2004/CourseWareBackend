// NoteRepository.java
package com.example.demo.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import com.example.demo.entity.Note;
import java.util.List;
public interface NoteRepository extends JpaRepository<Note, Long> {
    List<Note> findByChapterId(Long chapterId);
}

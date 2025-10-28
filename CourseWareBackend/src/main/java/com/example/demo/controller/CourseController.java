// src/main/java/com/example/courseware/controller/CourseController.java
package com.example.demo.controller;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import com.example.demo.repository.*;
import com.example.demo.entity.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.example.demo.security.CustomUserDetails;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.beans.factory.annotation.Value;
import java.nio.file.*;
import java.io.IOException;
import org.springframework.util.StringUtils;

@RestController
@RequestMapping("/api")
public class CourseController {

    private final CourseRepository courseRepo;
    private final UserRepository userRepo;
    private final ChapterRepository chapterRepo;
    private final NoteRepository noteRepo;
    private final VideoRepository videoRepo;
    private final EnrollmentRepository enrollmentRepo;

    @Value("${file.upload-dir}")
    private String uploadDir;

    public CourseController(CourseRepository courseRepo, UserRepository userRepo, ChapterRepository chapterRepo,
                            NoteRepository noteRepo, VideoRepository videoRepo, EnrollmentRepository enrollmentRepo) {
        this.courseRepo = courseRepo;
        this.userRepo = userRepo;
        this.chapterRepo = chapterRepo;
        this.noteRepo = noteRepo;
        this.videoRepo = videoRepo;
        this.enrollmentRepo = enrollmentRepo;
    }

    // ADMIN: create course and assign teacher
    @PostMapping("/admin/courses")
    public ResponseEntity<?> createCourse(@RequestBody CreateCourseRequest req) {
        Optional<User> teacherOpt = userRepo.findById(req.teacherId());
        if (teacherOpt.isEmpty()) return ResponseEntity.badRequest().body("Teacher not found");
        Course c = new Course();
        c.setTitle(req.title());
        c.setDescription(req.description());
        c.setTeacher(teacherOpt.get());
        c.setStatus(CourseStatus.DRAFT);
        courseRepo.save(c);
        return ResponseEntity.ok(c);
    }

    // TEACHER: upload syllabus file and publish course
    @PostMapping("/teacher/courses/{courseId}/upload-syllabus")
    public ResponseEntity<?> uploadSyllabus(@PathVariable Long courseId, @RequestParam("file") MultipartFile file,
                                            @AuthenticationPrincipal CustomUserDetails userDetails) throws IOException {
        Course course = courseRepo.findById(courseId).orElseThrow();
        // check teacher owns course
        if (!course.getTeacher().getId().equals(userDetails.getUser().getId())) {
            return ResponseEntity.status(403).body("Not allowed");
        }
        String filename = System.currentTimeMillis() + "_" + StringUtils.cleanPath(file.getOriginalFilename());
        Path path = Paths.get(uploadDir).resolve(filename);
        Files.createDirectories(path.getParent());
        Files.copy(file.getInputStream(), path, StandardCopyOption.REPLACE_EXISTING);
        course.setSyllabusPath(filename);
        courseRepo.save(course);
        return ResponseEntity.ok(Map.of("filename", filename));
    }

    @PostMapping("/teacher/courses/{courseId}/publish")
    public ResponseEntity<?> publishCourse(@PathVariable Long courseId, @AuthenticationPrincipal CustomUserDetails userDetails) {
        Course course = courseRepo.findById(courseId).orElseThrow();
        if (!course.getTeacher().getId().equals(userDetails.getUser().getId())) {
            return ResponseEntity.status(403).body("Not allowed");
        }
        course.setStatus(CourseStatus.PUBLISHED);
        courseRepo.save(course);
        return ResponseEntity.ok(course);
    }

    // TEACHER: add chapter
    @PostMapping("/teacher/courses/{courseId}/chapters")
    public ResponseEntity<?> addChapter(@PathVariable Long courseId, @RequestBody Chapter chReq,
                                        @AuthenticationPrincipal CustomUserDetails userDetails) {
        Course course = courseRepo.findById(courseId).orElseThrow();
        if (!course.getTeacher().getId().equals(userDetails.getUser().getId())) {
            return ResponseEntity.status(403).body("Not allowed");
        }
        Chapter ch = new Chapter();
        ch.setTitle(chReq.getTitle());
        ch.setDescription(chReq.getDescription());
        ch.setCourse(course);
        chapterRepo.save(ch);
        return ResponseEntity.ok(ch);
    }

    // TEACHER: add note (file or text)
    @PostMapping("/teacher/chapters/{chapterId}/notes")
    public ResponseEntity<?> addNote(@PathVariable Long chapterId,
                                     @RequestParam(value = "file", required = false) MultipartFile file,
                                     @RequestParam(value = "content", required = false) String content,
                                     @RequestParam("noteTitle") String noteTitle,
                                     @AuthenticationPrincipal CustomUserDetails userDetails) throws IOException {
        Chapter chapter = chapterRepo.findById(chapterId).orElseThrow();
        Course course = chapter.getCourse();
        if (!course.getTeacher().getId().equals(userDetails.getUser().getId())) {
            return ResponseEntity.status(403).body("Not allowed");
        }
        Note note = new Note();
        note.setNoteTitle(noteTitle);
        note.setContent(content);
        if (file != null) {
            String filename = System.currentTimeMillis() + "_" + StringUtils.cleanPath(file.getOriginalFilename());
            Path path = Paths.get(uploadDir).resolve(filename);
            Files.createDirectories(path.getParent());
            Files.copy(file.getInputStream(), path, StandardCopyOption.REPLACE_EXISTING);
            note.setFilePath(filename);
        }
        note.setChapter(chapter);
        noteRepo.save(note);
        return ResponseEntity.ok(note);
    }

    // TEACHER: add youtube video
    @PostMapping("/teacher/chapters/{chapterId}/videos")
    public ResponseEntity<?> addVideo(@PathVariable Long chapterId, @RequestBody Map<String,String> body,
                                      @AuthenticationPrincipal CustomUserDetails userDetails) {
        Chapter chapter = chapterRepo.findById(chapterId).orElseThrow();
        Course course = chapter.getCourse();
        if (!course.getTeacher().getId().equals(userDetails.getUser().getId())) {
            return ResponseEntity.status(403).body("Not allowed");
        }
        String title = body.get("title");
        String url = body.get("url");
        Video v = new Video();
        v.setVideoTitle(title);
        v.setYoutubeUrl(url);
        v.setChapter(chapter);
        videoRepo.save(v);
        return ResponseEntity.ok(v);
    }

    // STUDENT: view available courses (PUBLISHED)
    @GetMapping("/student/courses")
    public ResponseEntity<?> availableCourses() {
        List<Course> list = courseRepo.findByStatus(CourseStatus.PUBLISHED);
        return ResponseEntity.ok(list);
    }

    // STUDENT: enroll
    @PostMapping("/student/courses/{courseId}/enroll")
    public ResponseEntity<?> enroll(@PathVariable Long courseId, @AuthenticationPrincipal CustomUserDetails userDetails) {
        Long studentId = userDetails.getUser().getId();
        if (enrollmentRepo.existsByStudentIdAndCourseId(studentId, courseId)) {
            return ResponseEntity.badRequest().body("Already enrolled");
        }
        Enrollment e = new Enrollment();
        e.setStudent(userDetails.getUser());
        e.setCourse(courseRepo.findById(courseId).orElseThrow());
        enrollmentRepo.save(e);
        return ResponseEntity.ok(Map.of("message","enrolled"));
    }

    // STUDENT: view course content (chapters, notes, videos)
    @GetMapping("/student/courses/{courseId}/content")
    public ResponseEntity<?> courseContent(@PathVariable Long courseId, @AuthenticationPrincipal CustomUserDetails userDetails) {
        // ensure student is enrolled (basic check)
        if (!enrollmentRepo.existsByStudentIdAndCourseId(userDetails.getUser().getId(), courseId)) {
            return ResponseEntity.status(403).body("Not enrolled");
        }
        List<Chapter> chapters = chapterRepo.findByCourseId(courseId);
        // For each chapter fetch notes and videos and return structure
        // Simplified: return chapters and rely on frontend to fetch notes/videos per chapter endpoints
        return ResponseEntity.ok(chapters);
    }

    // Helper DTO classes or records
    public static record CreateCourseRequest(String title, String description, Long teacherId) {}
}

package com.example.notes;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class NoteController {

    record NewNote(String text) {
    }

    private final NoteRepository notes;
    private final String version;

    NoteController(NoteRepository notes, @Value("${app.version}") String version) {
        this.notes = notes;
        this.version = version;
    }

    @GetMapping("/api/notes")
    List<Note> list() {
        return notes.findAll();
    }

    @PostMapping("/api/notes")
    @ResponseStatus(HttpStatus.CREATED)
    Note create(@RequestBody NewNote request) {
        return notes.save(new Note(request.text()));
    }

    /** Shows which machine and version answered, which matters once there is more than one. */
    @GetMapping("/api/info")
    Map<String, String> info() throws UnknownHostException {
        return Map.of("host", InetAddress.getLocalHost().getHostName(), "version", version);
    }
}

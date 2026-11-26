package org.todo.controller;

import org.junit.jupiter.api.Test;
import org.todo.IntegrationTestBase;
import org.todo.pojos.Account;
import org.todo.pojos.Note;
import org.springframework.mock.web.MockMultipartFile;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AttachmentControllerTest extends IntegrationTestBase {

    private Note makeNote(Account account) {
        Note note = new Note("Attachment note", "note content", null);
        note.setAccount(account);
        return noteRepository.save(note);
    }

    @Test
    void uploadListDownloadAndDeleteAttachment() throws Exception {
        Account account = createVerifiedAccount("files@example.com", "Password123");
        Note note = makeNote(account);
        byte[] bytes = "hello attachment".getBytes();

        mockMvc.perform(multipart("/notes/" + note.getId() + "/attachments")
                .file(new MockMultipartFile("file", "hello.txt", "text/plain", bytes))
                .header("Authorization", authHeader(account)))
                .andExpect(status().isCreated())
                .andExpect(content().string("File uploaded successfully"));

        var attachment = attachmentRepository.findByNote(note).getFirst();
        assertArrayEquals(bytes, attachment.getData());
        assertEquals("hello.txt", attachment.getOriginalFileName());
        assertEquals("text/plain", attachment.getContentType());

        mockMvc.perform(get("/notes/" + note.getId() + "/attachments")
                .header("Authorization", authHeader(account)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].originalFileName").value("hello.txt"))
                .andExpect(jsonPath("$[0].fileSize").value(bytes.length));

        mockMvc.perform(get("/notes/" + note.getId() + "/attachments/" + attachment.getId())
                .header("Authorization", authHeader(account)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/plain"))
                .andExpect(header().string("Content-Disposition", containsString("hello.txt")))
                .andExpect(content().bytes(bytes));

        mockMvc.perform(delete("/notes/" + note.getId() + "/attachments/" + attachment.getId())
                .header("Authorization", authHeader(account)))
                .andExpect(status().isOk());
        assertFalse(attachmentRepository.existsById(attachment.getId()));

        mockMvc.perform(get("/notes/" + note.getId() + "/attachments")
                .header("Authorization", authHeader(account)))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void uploadPdfAndPngMimeTypesAreAccepted() throws Exception {
        Account account = createVerifiedAccount("mimefiles@example.com", "Password123");
        Note note = makeNote(account);

        mockMvc.perform(multipart("/notes/" + note.getId() + "/attachments")
                .file(new MockMultipartFile("file", "file.pdf", "application/pdf", new byte[]{1,2,3}))
                .header("Authorization", authHeader(account)))
                .andExpect(status().isCreated());

        mockMvc.perform(multipart("/notes/" + note.getId() + "/attachments")
                .file(new MockMultipartFile("file", "image.png", "image/png", new byte[]{4,5,6}))
                .header("Authorization", authHeader(account)))
                .andExpect(status().isCreated());

        assertEquals(2, attachmentRepository.findByNote(note).size());
    }

    @Test
    void emptyFileUploadIsRejected() throws Exception {
        Account account = createVerifiedAccount("emptyfile@example.com", "Password123");
        Note note = makeNote(account);
        mockMvc.perform(multipart("/notes/" + note.getId() + "/attachments")
                .file(new MockMultipartFile("file", "empty.txt", "text/plain", new byte[0]))
                .header("Authorization", authHeader(account)))
                .andExpect(status().is5xxServerError());
        assertEquals(0, attachmentRepository.count());
    }

    @Test
    void unsupportedMimeTypeIsRejected() throws Exception {
        Account account = createVerifiedAccount("invalidfile@example.com", "Password123");
        Note note = makeNote(account);
        mockMvc.perform(multipart("/notes/" + note.getId() + "/attachments")
                .file(new MockMultipartFile("file", "script.exe", "application/octet-stream", new byte[]{1}))
                .header("Authorization", authHeader(account)))
                .andExpect(status().is5xxServerError());
        assertEquals(0, attachmentRepository.count());
    }

    @Test
    void missingAttachmentReturns404() throws Exception {
        Account account = createVerifiedAccount("missingattachment@example.com", "Password123");
        Note note = makeNote(account);
        mockMvc.perform(get("/notes/" + note.getId() + "/attachments/99999")
                .header("Authorization", authHeader(account)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/notes/" + note.getId() + "/attachments/99999")
                .header("Authorization", authHeader(account)))
                .andExpect(status().isNotFound());
    }

    @Test
    void attachmentIsNotAccessibleViaAnotherUsersNote() throws Exception {
        Account owner = createVerifiedAccount("attachmentowner@example.com", "Password123");
        Account other = createVerifiedAccount("attachmentother@example.com", "Password123");
        Note note = makeNote(owner);
        var saved = new org.todo.pojos.Attachment();
        saved.setNote(note);
        saved.setOriginalFileName("private.txt");
        saved.setContentType("text/plain");
        saved.setData("secret".getBytes());
        saved.setFileSize(6);
        attachmentRepository.save(saved);

        mockMvc.perform(get("/notes/" + note.getId() + "/attachments/" + saved.getId())
                .header("Authorization", authHeader(other)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/notes/" + note.getId() + "/attachments")
                .header("Authorization", authHeader(other)))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletingNoteAlsoDeletesItsAttachments() throws Exception {
        Account account = createVerifiedAccount("deletenoteattachment@example.com", "Password123");
        Note note = makeNote(account);
        org.todo.pojos.Attachment attachment = new org.todo.pojos.Attachment();
        attachment.setNote(note);
        attachment.setOriginalFileName("x.txt");
        attachment.setContentType("text/plain");
        attachment.setData(new byte[]{1});
        attachment.setFileSize(1);
        attachmentRepository.save(attachment);

        mockMvc.perform(delete("/notes/" + note.getId()).header("Authorization", authHeader(account)))
                .andExpect(status().isOk());
        assertFalse(noteRepository.existsById(note.getId()));
        assertFalse(attachmentRepository.existsById(attachment.getId()));
    }
}

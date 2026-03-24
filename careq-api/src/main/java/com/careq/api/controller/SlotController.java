package com.careq.api.controller;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.careq.api.dto.Slot;
import com.careq.api.service.SlotService;

@RestController
@RequestMapping("/slots")
public class SlotController {

    private final SlotService slotService;

    @Autowired
    public SlotController(SlotService slotService) {
        this.slotService = slotService;
    }

    // Admin: Create slots
    @PostMapping
    public ResponseEntity<List<Slot>> createSlots(@RequestBody List<Slot> slots) {
        return ResponseEntity.ok(slotService.createSlots(slots));
    }

    // Admin/Doctor/Nurse: Get all slots (for management view)
    @GetMapping
    public ResponseEntity<List<Slot>> getAllSlots() {
        return ResponseEntity.ok(slotService.getAllSlots());
    }

    // Admin: Delete slot
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteSlot(@PathVariable String id) {
        slotService.deleteSlot(id);
        return ResponseEntity.noContent().build();
    }

    // Doctor: Accept slot availability
    @PostMapping("/{id}/doctor-accept")
    public ResponseEntity<Slot> doctorAccept(@PathVariable String id, @RequestBody Map<String, String> body) {
        String doctorId = body.get("doctorId");
        return ResponseEntity.ok(slotService.confirmDoctorAvailability(id, doctorId));
    }

    // Nurse: Accept slot availability
    @PostMapping("/nurse-accept")
    public ResponseEntity<Slot> nurseAccept(@RequestBody Map<String, String> body) {
        LocalDate date = LocalDate.parse(body.get("date"));
        LocalTime startTime = LocalTime.parse(body.get("startTime"));
        String nurseId = body.get("nurseId");
        return ResponseEntity.ok(slotService.confirmNurseAvailability(date, startTime, nurseId));
    }

    // Patient: Get available slots (confirmed by nurses)
    @GetMapping("/available")
    public ResponseEntity<List<Slot>> getAvailableSlots() {
        return ResponseEntity.ok(slotService.getAvailableSlots());
    }

    // Patient: Get booked slots for a specific patient
    @GetMapping("/patient/{patientId}")
    public ResponseEntity<List<Slot>> getPatientSlots(@PathVariable String patientId) {
        return ResponseEntity.ok(slotService.getPatientSlots(patientId));
    }

    // Patient: Lock slot
    @PostMapping("/{id}/lock")
    public ResponseEntity<?> lockSlot(@PathVariable String id, @RequestBody Map<String, String> body) {
        String patientId = body.get("patientId");
        try {
            return ResponseEntity.ok(slotService.lockSlot(id, patientId));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // Patient: Reserve slot by time (for grouping/round-robin flow)
    @PostMapping("/reserve-by-time")
    public ResponseEntity<?> reserveSlotByTime(@RequestBody Map<String, String> body) {
        LocalDate date = LocalDate.parse(body.get("date"));
        LocalTime startTime = LocalTime.parse(body.get("startTime"));
        String patientId = body.get("patientId");
        try {
            return ResponseEntity.ok(slotService.lockSlotByTime(date, startTime, patientId));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // Patient: Confirm booking
    @PostMapping("/{id}/book")
    public ResponseEntity<?> confirmBooking(@PathVariable String id, @RequestBody Map<String, String> body) {
        String patientId = body.get("patientId");
        try {
            return ResponseEntity.ok(slotService.confirmBooking(id, patientId));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // Patient: Release lock
    @PostMapping("/{id}/release")
    public ResponseEntity<?> releaseSlot(@PathVariable String id, @RequestBody Map<String, String> body) {
        String patientId = body.get("patientId");
        try {
            return ResponseEntity.ok(slotService.releaseSlot(id, patientId));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/test-api")
    public ResponseEntity<String> testApi() {
        return ResponseEntity.ok("Slot API is working");
    }
}

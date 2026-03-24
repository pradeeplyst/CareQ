package com.careq.api.repository;

import com.careq.api.model.MeetingDetails;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;
import java.util.List;

@Repository
public interface MeetingDetailsRepository extends JpaRepository<MeetingDetails, UUID> {
        Optional<MeetingDetails> findByMeetingUuid(String meetingUuid);

        List<MeetingDetails> findByMeetingId(String meetingId);

        // For Scheduler
        List<MeetingDetails> findByStatusAndTranscriptSentFalseAndTranscriptCheckExhaustedFalse(String status);

        List<MeetingDetails> findByStatusAndIsNotifiedFalse(String status);

        List<MeetingDetails> findByStatus(String status);

        List<MeetingDetails> findByCreatedBy(String createdBy);

        List<MeetingDetails> findByCreatedByIn(java.util.Collection<String> createdBys);

        // Filter for Upcoming Meetings (Start Time >= Current Time, with Status)
        List<MeetingDetails> findByCreatedByAndStatusAndStartTimeGreaterThanEqualOrderByStartTimeAsc(String createdBy,
                        String status, String startTime);

        List<MeetingDetails> findByCreatedByAndStartTimeGreaterThanEqualOrderByStartTimeAsc(String createdBy,
                        String startTime);

        // Filter for Past Meetings (Start Time < Current Time)
        List<MeetingDetails> findByCreatedByAndStartTimeLessThanOrderByStartTimeDesc(String createdBy,
                        String startTime);

        List<MeetingDetails> findByDoctorEmail(String doctorEmail);

        List<MeetingDetails> findByNurseEmail(String nurseEmail);
}

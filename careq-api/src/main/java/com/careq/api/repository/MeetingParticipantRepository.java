package com.careq.api.repository;

import com.careq.api.model.MeetingParticipant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;
import java.util.List;

@Repository
public interface MeetingParticipantRepository extends JpaRepository<MeetingParticipant, UUID> {
    List<MeetingParticipant> findByMeetingUuid(String meetingUuid);

    void deleteByMeetingUuid(String meetingUuid);
}

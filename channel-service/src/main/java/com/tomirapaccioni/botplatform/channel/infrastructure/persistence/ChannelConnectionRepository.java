package com.tomirapaccioni.botplatform.channel.infrastructure.persistence;

import com.tomirapaccioni.botplatform.channel.domain.ChannelConnection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

import java.util.List;

@Repository
public interface ChannelConnectionRepository extends JpaRepository<ChannelConnection, Long> {

    Optional<ChannelConnection> findByIdAndStatus(Long id, String status);

    List<ChannelConnection> findByUserId(Long userId);
}

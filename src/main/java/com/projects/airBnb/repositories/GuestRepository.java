package com.projects.airBnb.repositories;

import com.projects.airBnb.entities.Guest;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GuestRepository extends JpaRepository<Guest, Long> {
}
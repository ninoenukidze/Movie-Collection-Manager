package com.moviecollection.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.moviecollection.entity.Director;

@Repository
public interface DirectorRepository extends JpaRepository<Director, Long> {
}

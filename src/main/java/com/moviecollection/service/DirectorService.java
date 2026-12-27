package com.moviecollection.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.moviecollection.dto.DirectorRequest;
import com.moviecollection.dto.DirectorResponse;
import com.moviecollection.entity.Director;
import com.moviecollection.exception.ResourceNotFoundException;
import com.moviecollection.repository.DirectorRepository;

@Service
public class DirectorService {

    private static final Logger log = LoggerFactory.getLogger(DirectorService.class);

    private final DirectorRepository directorRepository;

    public DirectorService(DirectorRepository directorRepository) {
        this.directorRepository = directorRepository;
    }

    @Transactional
    public DirectorResponse createDirector(DirectorRequest request) {
        Director director = new Director();
        director.setName(request.name());
        director.setCountry(request.country());
        Director saved = directorRepository.save(director);
        log.info("Director created: id={}, name='{}'", saved.getId(), saved.getName());
        return DirectorResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public Page<DirectorResponse> getAllDirectors(Pageable pageable) {
        log.debug("Listing directors: page={}, size={}, sort={}",
                pageable.getPageNumber(), pageable.getPageSize(), pageable.getSort());
        return directorRepository.findAll(pageable).map(DirectorResponse::from);
    }

    @Transactional(readOnly = true)
    public DirectorResponse getDirectorById(Long id) {
        return DirectorResponse.from(findDirector(id));
    }

    @Transactional
    public DirectorResponse updateDirector(Long id, DirectorRequest request) {
        Director director = findDirector(id);
        director.setName(request.name());
        director.setCountry(request.country());
        log.info("Director updated: id={}, name='{}'", id, director.getName());
        // No save() needed: changes to a loaded entity are written when the transaction commits
        return DirectorResponse.from(director);
    }

    @Transactional
    public void deleteDirector(Long id) {
        // The director's movies are deleted too (cascade on Director.movies)
        directorRepository.delete(findDirector(id));
        log.info("Director deleted (with their movies): id={}", id);
    }

    private Director findDirector(Long id) {
        return directorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Director", id));
    }
}

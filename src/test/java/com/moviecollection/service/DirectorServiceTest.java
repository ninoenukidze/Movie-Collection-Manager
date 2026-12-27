package com.moviecollection.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.moviecollection.dto.DirectorRequest;
import com.moviecollection.dto.DirectorResponse;
import com.moviecollection.entity.Director;
import com.moviecollection.exception.ResourceNotFoundException;
import com.moviecollection.repository.DirectorRepository;

@ExtendWith(MockitoExtension.class)
class DirectorServiceTest {

    @Mock
    private DirectorRepository directorRepository;

    @InjectMocks
    private DirectorService directorService;

    @Test
    void createDirector_savesAndReturnsDirector() {
        when(directorRepository.save(any(Director.class))).thenAnswer(invocation -> {
            Director saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        DirectorResponse response = directorService.createDirector(new DirectorRequest("Christopher Nolan", "UK"));

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.name()).isEqualTo("Christopher Nolan");
        assertThat(response.country()).isEqualTo("UK");
    }

    @Test
    void getAllDirectors_returnsRequestedPage() {
        Pageable pageable = PageRequest.of(0, 5);
        when(directorRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(director(1L)), pageable, 1));

        Page<DirectorResponse> page = directorService.getAllDirectors(pageable);

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent()).extracting(DirectorResponse::name).containsExactly("Christopher Nolan");
    }

    @Test
    void getDirectorById_returnsDirector() {
        when(directorRepository.findById(1L)).thenReturn(Optional.of(director(1L)));

        DirectorResponse response = directorService.getDirectorById(1L);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.name()).isEqualTo("Christopher Nolan");
    }

    @Test
    void getDirectorById_throwsWhenDirectorMissing() {
        when(directorRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> directorService.getDirectorById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Director not found with id 99");
    }

    @Test
    void updateDirector_changesNameAndCountry() {
        Director director = director(1L);
        when(directorRepository.findById(1L)).thenReturn(Optional.of(director));

        DirectorResponse response = directorService.updateDirector(1L, new DirectorRequest("Denis Villeneuve", "Canada"));

        assertThat(director.getName()).isEqualTo("Denis Villeneuve");
        assertThat(director.getCountry()).isEqualTo("Canada");
        assertThat(response.name()).isEqualTo("Denis Villeneuve");
    }

    @Test
    void updateDirector_throwsWhenDirectorMissing() {
        when(directorRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> directorService.updateDirector(99L, new DirectorRequest("Name", null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteDirector_deletesExistingDirector() {
        Director director = director(1L);
        when(directorRepository.findById(1L)).thenReturn(Optional.of(director));

        directorService.deleteDirector(1L);

        verify(directorRepository).delete(director);
    }

    @Test
    void deleteDirector_throwsWhenDirectorMissing() {
        when(directorRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> directorService.deleteDirector(99L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(directorRepository, never()).delete(any());
    }

    private static Director director(Long id) {
        Director director = new Director();
        director.setId(id);
        director.setName("Christopher Nolan");
        director.setCountry("UK");
        return director;
    }
}

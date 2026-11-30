package group3.la_panchina.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.DayOfWeek;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import group3.la_panchina.models.WeeklyClosure;
import group3.la_panchina.repositories.WeeklyClosureRepository;

/**
 * The startup seeding replaces the old hardcoded "closed Mondays" rule, so it is
 * load-bearing behaviour and gets tested like any other feature.
 */
public class BookingDataSetupTest {

    @Mock
    private WeeklyClosureRepository weeklyClosureRepository;

    private BookingDataSetup setup;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        setup = new BookingDataSetup(weeklyClosureRepository);
    }

    // SUCCESS: an untouched database gets Monday closed, matching the old behaviour
    @Test
    void SeedsMondayOnAnEmptyTable() {
        when(weeklyClosureRepository.count()).thenReturn(0L);

        setup.run();

        ArgumentCaptor<WeeklyClosure> captor = ArgumentCaptor.forClass(WeeklyClosure.class);
        verify(weeklyClosureRepository).save(captor.capture());
        assertEquals(DayOfWeek.MONDAY, captor.getValue().getDayOfWeek());
    }

    // SUCCESS: an existing schedule is left alone, so an admin's edits survive restarts
    @Test
    void DoesNotReseedWhenClosuresAlreadyExist() {
        when(weeklyClosureRepository.count()).thenReturn(2L);

        setup.run();

        verify(weeklyClosureRepository, never()).save(any());
    }
}

package com.domesticworker.management.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.domesticworker.management.domain.Employer;
import com.domesticworker.management.domain.Worker;
import com.domesticworker.management.repository.EmployerRepository;
import com.domesticworker.management.repository.WorkerRepository;

import com.domesticworker.management.domain.Assignment;
import com.domesticworker.management.domain.AssignmentStatus;
import com.domesticworker.management.repository.AssignmentRepository;
import com.domesticworker.management.repository.WorkReportRepository;

@Service
public class AssignmentService {

    @Autowired
    private EmployerRepository employerRepository;

    @Autowired
    private WorkerRepository workerRepository;

    @Autowired
    private AssignmentRepository assignmentRepository;

    @Autowired
    private WorkReportRepository workReportRepository;

    // CREATE: Save a new assignment
    public Assignment saveAssignment(Assignment assignment) {

        // Check required employer and worker
        if (assignment.getEmployer() == null
                || assignment.getEmployer().getId() == null
                || assignment.getWorker() == null
                || assignment.getWorker().getId() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please select both an employer and a worker"
            );
        }

        // Retrieve existing employer from database
        Employer employer = employerRepository.findById(
                assignment.getEmployer().getId()
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Employer not found"
        ));

        // Retrieve existing worker from database
        Worker worker = workerRepository.findById(
                assignment.getWorker().getId()
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Worker not found"
        ));

        // Attach existing database records
        assignment.setEmployer(employer);
        assignment.setWorker(worker);

        // Check assignment date
        if (assignment.getStartDate() == null
                || assignment.getStartDate().isBefore(LocalDate.now())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Assignment date cannot be in the past"
            );
        }

        // Check assignment duration
        if (assignment.getDurationDays() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Assignment duration must be greater than zero"
            );
        }

        // New assignments always start as REQUESTED
        assignment.setStatus(AssignmentStatus.REQUESTED);

        return assignmentRepository.save(assignment);
    }

    // READ ALL
    public List<Assignment> getAllAssignments() {
        return assignmentRepository.findAll();
    }

    // READ ONE
    public Optional<Assignment> getAssignmentById(UUID id) {
        return assignmentRepository.findById(id);
    }

    // UPDATE
    public Assignment updateAssignment(UUID id, Assignment assignment) {

        Optional<Assignment> existing =
                assignmentRepository.findById(id);

        if (existing.isEmpty()) {
            return null;
        }

        Assignment current = existing.get();

        current.setStartDate(assignment.getStartDate());
        current.setDuties(assignment.getDuties());
        current.setDurationDays(assignment.getDurationDays());
        current.setEmployer(assignment.getEmployer());
        current.setWorker(assignment.getWorker());

        // Status cannot be changed through general PUT
        return assignmentRepository.save(current);
    }

    // DELETE: Delete assignment only when it has no work reports
    public String deleteAssignment(UUID id) {

        if (!assignmentRepository.existsById(id)) {
            return "The assignment with that id does not exist";
        }

        // Check whether the assignment has work reports
        if (workReportRepository.existsByAssignment_Id(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "That assignment has work reports, delete them first"
            );
        }

        assignmentRepository.deleteById(id);

        return "Assignment deleted successfully";
    }

    // FIND BY STATUS
    public List<Assignment> findByStatus(AssignmentStatus status) {
        return assignmentRepository
                .findByStatusOrderByStartDateAsc(status);
    }

    // B3: Find assignments between two dates
    public List<Assignment> findBetween(
            LocalDate start, LocalDate end) {

        return assignmentRepository
                .findByStartDateBetweenOrderByStartDateAsc(start, end);
    }

    // Check whether the worker is available during the requested dates
    private void checkWorkerAvailability(Assignment assignment) {

        LocalDate newStart = assignment.getStartDate();

        if (newStart == null || assignment.getDurationDays() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid start date and duration are required"
            );
        }

        // Calculate the new assignment end date
        LocalDate newEnd = newStart.plusDays(
                assignment.getDurationDays() - 1
        );

        // Find the worker's existing ASSIGNED assignments
        List<Assignment> existingAssignments =
                assignmentRepository.findByWorker_IdAndStatus(
                        assignment.getWorker().getId(),
                        AssignmentStatus.ASSIGNED
                );

        for (Assignment existing : existingAssignments) {

            LocalDate existingStart = existing.getStartDate();

            LocalDate existingEnd = existingStart.plusDays(
                    existing.getDurationDays() - 1
            );

            // Check whether the two date ranges overlap
            boolean overlapping =
                    !newStart.isAfter(existingEnd)
                    && !newEnd.isBefore(existingStart);

            if (overlapping) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "This worker already has an assigned job during these dates"
                );
            }
        }
    }

    // D2: Change assignment status
    public String updateAssignmentStatus(
            UUID id, AssignmentStatus newStatus) {

        Optional<Assignment> optionalAssignment =
                assignmentRepository.findById(id);

        if (optionalAssignment.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "The assignment with that id does not exist"
            );
        }

        Assignment assignment = optionalAssignment.get();
        AssignmentStatus currentStatus = assignment.getStatus();

        boolean allowed = false;

        if (currentStatus == AssignmentStatus.REQUESTED) {
            allowed = newStatus == AssignmentStatus.ASSIGNED
                    || newStatus == AssignmentStatus.TERMINATED;

        } else if (currentStatus == AssignmentStatus.ASSIGNED) {
            allowed = newStatus == AssignmentStatus.FINISHED
                    || newStatus == AssignmentStatus.TERMINATED;
        }

        if (!allowed) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot change status from " + currentStatus
                            + " to " + newStatus
            );
        }

        // Check availability before approving the assignment
        if (newStatus == AssignmentStatus.ASSIGNED) {
            checkWorkerAvailability(assignment);
        }

        assignment.setStatus(newStatus);
        assignmentRepository.save(assignment);

        return "Assignment status updated successfully";
    }

    // F1: Assignment statistics by status
    public List<Object[]> getAssignmentStatsByStatus() {
        return assignmentRepository.countAssignmentsByStatus();
    }

    // F2: Cancel worker assignments
    public String cancelWorkerAssignments(UUID workerId, LocalDate date) {

        int cancelled = assignmentRepository.cancelWorkerAssignments(
                workerId,
                date,
                AssignmentStatus.TERMINATED,
                AssignmentStatus.FINISHED
        );

        return cancelled + " assignments cancelled";
    }

    // Bonus 2: Pagination
    public Page<Assignment> getAssignmentsPage(Pageable pageable) {
        return assignmentRepository.findAll(pageable);
    }
}
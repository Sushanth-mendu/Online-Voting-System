package com.electionvote;

import com.electionvote.model.Candidate;
import com.electionvote.model.Election;
import com.electionvote.repository.CandidateRepository;
import com.electionvote.repository.ElectionRepository;
import com.electionvote.repository.VoterRepository;
import com.electionvote.service.VoterService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.time.LocalDateTime;

@SpringBootApplication
public class ElectionVoteApplication {

    public static void main(String[] args) {
        SpringApplication.run(ElectionVoteApplication.class, args);
    }

    @Bean
    public CommandLineRunner initDemoData(VoterRepository voterRepository,
                                           ElectionRepository electionRepository,
                                           CandidateRepository candidateRepository,
                                           VoterService voterService,
                                           @Value("${app.demo-data-enabled:true}") boolean demoDataEnabled,
                                           @Value("${admin.bootstrap.email:}") String bootstrapAdminEmail,
                                           @Value("${admin.bootstrap.password:}") String bootstrapAdminPassword) {
        return args -> {
            boolean bootstrapEmailProvided = !bootstrapAdminEmail.isBlank();
            boolean bootstrapPasswordProvided = !bootstrapAdminPassword.isBlank();
            if (bootstrapEmailProvided != bootstrapPasswordProvided) {
                throw new IllegalStateException(
                        "Set both ADMIN_BOOTSTRAP_EMAIL and ADMIN_BOOTSTRAP_PASSWORD to create the initial administrator");
            }
            if (bootstrapEmailProvided) {
                voterService.bootstrapAdmin(bootstrapAdminEmail, bootstrapAdminPassword);
            }

            if (demoDataEnabled && electionRepository.count() == 0) {
                Election demoElection = new Election(
                        "Demo Election - Student Council Leadership 2026",
                        "Official demo election for institutional testing and demonstration.",
                        "Demo Campus",
                        "OPEN",
                        LocalDateTime.now().minusDays(1),
                        LocalDateTime.now().plusDays(30)
                );
                electionRepository.save(demoElection);

                Candidate c1 = new Candidate("Candidate A", "Student Voice Party", "President", "Platform focused on campus facility access and library hours.", null, demoElection);
                Candidate c2 = new Candidate("Candidate B", "Campus Unity", "President", "Platform focused on student health resources and academic support.", null, demoElection);
                candidateRepository.save(c1);
                candidateRepository.save(c2);
            }

            voterRepository.replacePlaceholderDistricts();
            candidateRepository.replacePlaceholderDistricts();
        };
    }
}

package com.electionvote.service;

import com.electionvote.dto.AdminRegistrationRequest;
import com.electionvote.dto.RegistrationRequest;
import com.electionvote.model.Voter;
import com.electionvote.repository.VoterRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class VoterService {

    private static final int MIN_ADMIN_PASSWORD_LENGTH = 16;

    private final VoterRepository voterRepository;
    private final PasswordEncoder passwordEncoder;
    private final IndianLocationService indianLocationService;

    public VoterService(VoterRepository voterRepository, PasswordEncoder passwordEncoder,
                        IndianLocationService indianLocationService) {
        this.voterRepository = voterRepository;
        this.passwordEncoder = passwordEncoder;
        this.indianLocationService = indianLocationService;
    }

    @Transactional
    public Voter registerVoter(RegistrationRequest request) {
        String nationalId = normalizeNationalId(request.getNationalId());
        if (findByNationalId(nationalId).isPresent()) {
            throw new IllegalArgumentException("Voter ID is already registered");
        }
        String mobileNumber = normalizeIndianMobileNumber(request.getMobileNumber());
        String constituency = indianLocationService.normalizeDistrictAndState(request.getConstituency());
        String accountId = UUID.randomUUID().toString();

        Voter voter = new Voter(
                "voter-" + accountId,
                accountId + "@voter.local.invalid",
                passwordEncoder.encode(UUID.randomUUID().toString()),
                "Registered Voter",
                nationalId,
                mobileNumber,
                constituency,
                "ROLE_VOTER"
        );
        return voterRepository.save(voter);
    }

    public static String normalizeIndianMobileNumber(String mobileNumber) {
        if (mobileNumber == null || mobileNumber.isBlank()) {
            throw new IllegalArgumentException("Enter your 10-digit Indian mobile number.");
        }
        String normalized = mobileNumber.trim().replaceAll("[\\s()-]", "");
        if (normalized.startsWith("+91")) {
            normalized = normalized.substring(3);
        } else if (normalized.startsWith("91") && normalized.length() == 12) {
            normalized = normalized.substring(2);
        }
        if (!normalized.matches("[6-9][0-9]{9}")) {
            throw new IllegalArgumentException("Enter a valid 10-digit Indian mobile number starting with 6, 7, 8, or 9.");
        }
        return normalized;
    }

    @Transactional
    public Voter registerAdmin(AdminRegistrationRequest request) {
        String email = normalizeEmail(request.getEmail());
        validateAdminPassword(request.getPassword());
        if (voterRepository.existsByUsername(email)) {
            throw new IllegalArgumentException("An account already uses this email as its username");
        }
        if (voterRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("Email is already registered");
        }

        return createAdmin(email, request.getPassword());
    }

    @Transactional
    public Voter bootstrapAdmin(String email, String password) {
        String normalizedEmail = normalizeEmail(email);
        validateAdminPassword(password);

        Optional<Voter> existing = voterRepository.findByEmailIgnoreCase(normalizedEmail);
        if (existing.isPresent()) {
            if ("ROLE_ADMIN".equals(existing.get().getRole())) {
                return existing.get();
            }
            throw new IllegalStateException("The bootstrap email already belongs to a non-administrator account");
        }
        if (voterRepository.existsByUsername(normalizedEmail)) {
            throw new IllegalStateException("The bootstrap email is already used as an account username");
        }
        return createAdmin(normalizedEmail, password);
    }

    private Voter createAdmin(String email, String password) {
        Voter admin = new Voter(
                email,
                email,
                passwordEncoder.encode(password),
                "Administrator",
                "ADM-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(),
                "0000000000",
                "System Central",
                "ROLE_ADMIN"
        );
        return voterRepository.save(admin);
    }

    private static void validateAdminPassword(String password) {
        if (password == null || password.length() < MIN_ADMIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException(
                    "Administrator passwords must be at least " + MIN_ADMIN_PASSWORD_LENGTH + " characters long");
        }
    }

    public Optional<Voter> findByUsername(String username) {
        return voterRepository.findByUsername(username);
    }

    @Transactional
    public Voter updateConstituency(String username, String constituency) {
        Voter voter = findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Voter account not found"));
        voter.setConstituency(indianLocationService.normalizeDistrictAndState(constituency));
        return voterRepository.save(voter);
    }

    public Optional<Voter> findByEmail(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        return voterRepository.findByEmailIgnoreCase(normalizeEmail(email));
    }

    public Optional<Voter> findByNationalId(String nationalId) {
        if (nationalId == null || nationalId.isBlank()) {
            return Optional.empty();
        }
        String normalized = normalizeNationalId(nationalId);
        return voterRepository.findByNationalIdIgnoreCase(normalized)
                .or(() -> voterRepository.findAll().stream()
                        .filter(voter -> voter.getNationalId() != null)
                        .filter(voter -> hasNationalId(voter, normalized))
                        .findFirst());
    }

    private static boolean hasNationalId(Voter voter, String normalizedNationalId) {
        try {
            return normalizeNationalId(voter.getNationalId()).equals(normalizedNationalId);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public static String normalizeNationalId(String nationalId) {
        if (nationalId == null || nationalId.isBlank()) {
            throw new IllegalArgumentException("Enter your voter ID number.");
        }
        String normalized = nationalId.replaceAll("[\\s-]+", "").toUpperCase(Locale.ROOT);
        if (!normalized.matches("[A-Z0-9]+")) {
            throw new IllegalArgumentException("Voter ID numbers may contain only letters, numbers, spaces, and hyphens.");
        }
        return normalized;
    }

    private static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Enter an email address.");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public Optional<Voter> findById(Long id) {
        return voterRepository.findById(id);
    }

    public List<Voter> findAllVoters() {
        return voterRepository.findAll();
    }

    @Transactional
    public Voter save(Voter voter) {
        return voterRepository.save(voter);
    }
}

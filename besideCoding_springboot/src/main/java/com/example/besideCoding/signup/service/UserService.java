package com.example.besideCoding.signup.service;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.example.besideCoding.auth.PasswordService;
import com.example.besideCoding.signup.dto.EditProfileRequestDTO;
import com.example.besideCoding.signup.dto.SignupRequestDTO;
import com.example.besideCoding.signup.model.Users;
import com.example.besideCoding.signup.repository.UserRepository;

@Service
public class UserService {

    private static final int MIN_PASSWORD_LENGTH = 6;

    /** Usernames are used to sign in, so they must be unambiguous: no spaces and no "@". */
    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9._-]{3,30}$");

    private final UserRepository userRepository;
    private final Cloudinary cloudinary;
    private final PasswordService passwordService;

    public UserService(UserRepository userRepository, Cloudinary cloudinary, PasswordService passwordService) {
        this.userRepository = userRepository;
        this.cloudinary = cloudinary;
        this.passwordService = passwordService;
    }

    @Transactional
    public Users createUser(SignupRequestDTO request) {
        String email = normalizeEmail(request.getEmail());
        String name = request.getName() == null ? "" : request.getName().trim();
        String password = request.getPassword();

        if (email == null || !email.contains("@")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a valid e-mail address.");
        }
        if (!USERNAME.matcher(name).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Username must be 3-30 characters: letters, digits, '.', '_' or '-'.");
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Password must be at least " + MIN_PASSWORD_LENGTH + " characters.");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already exists");
        }
        if (userRepository.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That username is taken. Please choose another.");
        }

        Users user = new Users();
        user.setName(name);
        user.setEmail(email);
        user.setPassword(passwordService.hash(password));
        user.set_admin(false);
        user.setStatus(Users.Status.active);
        return userRepository.save(user);
    }

    /**
     * Verifies a username or e-mail with its password. A password stored in plain text by an
     * older version is accepted once and immediately re-saved as a BCrypt hash.
     */
    @Transactional
    public Optional<Users> signIn(String identifier, String password) {
        Optional<Users> found = findByLogin(identifier);
        if (found.isEmpty() || !passwordService.matches(password, found.get().getPassword())) {
            return Optional.empty();
        }
        Users user = found.get();
        if (passwordService.needsUpgrade(user.getPassword())) {
            user.setPassword(passwordService.hash(password));
            userRepository.save(user);
        }
        return Optional.of(user);
    }

    /**
     * Anything containing "@" is an e-mail; otherwise it is a username. A username shared by
     * several older accounts is ambiguous and never matches, so it cannot log into the wrong one.
     */
    private Optional<Users> findByLogin(String identifier) {
        String login = identifier == null ? "" : identifier.trim();
        if (login.isEmpty()) {
            return Optional.empty();
        }
        if (login.contains("@")) {
            return userRepository.findFirstByEmailIgnoreCase(login);
        }
        List<Users> matches = userRepository.findByNameIgnoreCase(login);
        return matches.size() == 1 ? Optional.of(matches.get(0)) : Optional.empty();
    }

    @Transactional
    public Users findOrCreateGoogleUser(String email, String name, String pictureUrl, String googleSubject) {
        Optional<Users> existing = userRepository.findFirstByEmailIgnoreCase(normalizeEmail(email));
        if (existing.isPresent()) {
            Users user = existing.get();
            boolean changed = false;
            if (user.getProfilePic() == null || user.getProfilePic().isBlank()) {
                user.setProfilePic(pictureUrl);
                changed = true;
            }
            return changed ? userRepository.save(user) : user;
        }

        Users user = new Users();
        user.setEmail(normalizeEmail(email));
        user.setName(name == null || name.isBlank() ? email : name);
        user.setProfilePic(pictureUrl);
        user.setPassword(null); // Google accounts have no local password
        user.set_admin(false);
        user.setStatus(Users.Status.active);
        return userRepository.save(user);
    }

    @Transactional
    public void updateProfile(Integer userId, EditProfileRequestDTO dto) {
        Users user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (hasText(dto.getName())) {
            user.setName(dto.getName().trim());
        }
        if (hasText(dto.getEmail())) {
            String email = normalizeEmail(dto.getEmail());
            if (!email.contains("@")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a valid e-mail address.");
            }
            if (!email.equalsIgnoreCase(user.getEmail()) && userRepository.existsByEmailIgnoreCase(email)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "That e-mail address is already in use.");
            }
            user.setEmail(email);
        }
        if (hasText(dto.getBio())) {
            user.setBio(dto.getBio());
        }
        if (hasText(dto.getCollege_or_company())) {
            user.setCollege_or_company(dto.getCollege_or_company());
        }
        if (hasText(dto.getGoogleId())) {
            user.setGoogleId(dto.getGoogleId());
        }
        if (hasText(dto.getLinkedinId())) {
            user.setLinkedinId(dto.getLinkedinId());
        }
        if (hasText(dto.getGithubId())) {
            user.setGithubId(dto.getGithubId());
        }
        if (hasText(dto.getPortfolioLink())) {
            user.setPortfolioLink(dto.getPortfolioLink());
        }
        userRepository.save(user);
    }

    public String uploadImageToCloudinary(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File to upload cannot be null or empty.");
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please upload an image file.");
        }
        Map<?, ?> result = cloudinary.uploader().upload(file.getBytes(), ObjectUtils.asMap("resource_type", "image"));
        String secureUrl = (String) result.get("secure_url");
        if (secureUrl == null) {
            throw new IOException("Cloudinary did not return a secure_url.");
        }
        return secureUrl;
    }

    public void updateProfilePicture(Integer userId, String imageUrl) {
        if (hasText(imageUrl)) {
            userRepository.updateProfilePic(userId, imageUrl);
        }
    }

    public Optional<Users> findById(int userId) {
        return userRepository.findById(userId);
    }

    public List<Users> getAllUsers() {
        return userRepository.findAll();
    }

    @Transactional
    public Users setStatus(int userId, Users.Status status) {
        Users user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        user.setStatus(status);
        return userRepository.save(user);
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static String normalizeEmail(String email) {
        return email == null ? null : email.trim();
    }
}

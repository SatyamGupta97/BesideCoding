package com.example.besideCoding.signup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.cloudinary.Cloudinary;
import com.example.besideCoding.auth.PasswordService;
import com.example.besideCoding.signup.dto.SignupRequestDTO;
import com.example.besideCoding.signup.model.Users;
import com.example.besideCoding.signup.repository.UserRepository;
import com.example.besideCoding.signup.service.UserService;

/** Sign-in by username or e-mail, and the sign-up rules that keep usernames unambiguous. */
class UserServiceSignInTest {

    private final PasswordService passwords = new PasswordService();
    private UserRepository repository;
    private UserService service;
    private Users satyam;

    @BeforeEach
    void setUp() {
        repository = mock(UserRepository.class);
        service = new UserService(repository, mock(Cloudinary.class), passwords);

        satyam = new Users();
        satyam.setId(4);
        satyam.setName("satyamk_09");
        satyam.setEmail("satyam@example.com");
        satyam.setPassword(passwords.hash("secret12"));

        when(repository.findFirstByEmailIgnoreCase(anyString())).thenReturn(Optional.empty());
        when(repository.findFirstByEmailIgnoreCase("satyam@example.com")).thenReturn(Optional.of(satyam));
        when(repository.findFirstByEmailIgnoreCase("SATYAM@example.com")).thenReturn(Optional.of(satyam));
        when(repository.findByNameIgnoreCase(anyString())).thenReturn(List.of());
        when(repository.findByNameIgnoreCase("satyamk_09")).thenReturn(List.of(satyam));
        when(repository.findByNameIgnoreCase("SatyamK_09")).thenReturn(List.of(satyam));
        when(repository.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void signsInWithTheUsername() {
        assertThat(service.signIn("satyamk_09", "secret12")).contains(satyam);
        assertThat(service.signIn("  SatyamK_09 ", "secret12")).contains(satyam);
    }

    @Test
    void signsInWithTheEmail() {
        assertThat(service.signIn("SATYAM@example.com", "secret12")).contains(satyam);
    }

    @Test
    void wrongPasswordOrUnknownLoginFails() {
        assertThat(service.signIn("satyamk_09", "wrong")).isEmpty();
        assertThat(service.signIn("nobody", "secret12")).isEmpty();
        assertThat(service.signIn("", "secret12")).isEmpty();
        assertThat(service.signIn(null, "secret12")).isEmpty();
    }

    @Test
    void anAmbiguousUsernameNeverSignsIntoEitherAccount() {
        Users twin = new Users();
        twin.setName("Satyam");
        twin.setPassword(passwords.hash("secret12"));
        Users other = new Users();
        other.setName("satyam");
        other.setPassword(passwords.hash("secret12"));
        when(repository.findByNameIgnoreCase("satyam")).thenReturn(List.of(twin, other));

        assertThat(service.signIn("satyam", "secret12")).isEmpty();
    }

    @Test
    void signUpRejectsATakenUsernameRegardlessOfCase() {
        when(repository.existsByNameIgnoreCase("SATYAMK_09")).thenReturn(true);

        assertThatThrownBy(() -> service.createUser(signup("SATYAMK_09", "new@example.com")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void signUpRejectsUsernamesThatCouldBeConfusedWithAnEmail() {
        for (String bad : new String[] {"ab", "has space", "me@site", "x".repeat(31)}) {
            assertThatThrownBy(() -> service.createUser(signup(bad, "new@example.com")))
                    .as(bad)
                    .isInstanceOfSatisfying(ResponseStatusException.class,
                            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        }
    }

    @Test
    void newAccountsHaveAHashedPasswordAndCanSignInByUsername() {
        Users created = service.createUser(signup("new.user-1", "new@example.com"));

        assertThat(created.getPassword()).startsWith("$2a$");
        assertThat(created.getName()).isEqualTo("new.user-1");
    }

    private static SignupRequestDTO signup(String name, String email) {
        SignupRequestDTO dto = new SignupRequestDTO();
        dto.setName(name);
        dto.setEmail(email);
        dto.setPassword("secret12");
        return dto;
    }
}

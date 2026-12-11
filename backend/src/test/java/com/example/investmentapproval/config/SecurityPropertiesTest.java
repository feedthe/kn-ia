package com.example.investmentapproval.config;

import com.example.investmentapproval.config.SecurityProperties.User;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** The user configuration is validated at startup. These are the mistakes it must catch. */
class SecurityPropertiesTest {

    private static final ValidatorFactory FACTORY = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = FACTORY.getValidator();

    @AfterAll
    static void close() {
        FACTORY.close();
    }

    @Test
    void acceptsAUserWithKnownRoles() {
        assertThat(violations(new User("carol", "{noop}secret", Set.of("APPROVER", "OPS")))).isEmpty();
    }

    @Test
    void rejectsAMistypedRole() {
        assertThat(violations(new User("carol", "{noop}secret", Set.of("APROVER")))).isNotEmpty();
    }

    @Test
    void rejectsAUserWithoutRolesOrWithoutAName() {
        assertThat(violations(new User("carol", "{noop}secret", Set.of()))).isNotEmpty();
        assertThat(violations(new User(" ", "{noop}secret", Set.of("APPROVER")))).isNotEmpty();
    }

    private static Set<?> violations(User user) {
        return VALIDATOR.validate(new SecurityProperties(List.of(user)));
    }
}

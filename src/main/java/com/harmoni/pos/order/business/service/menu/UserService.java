package com.harmoni.pos.order.business.service.menu;

import com.fasterxml.jackson.core.type.TypeReference;
import com.harmoni.pos.order.business.service.rest.RestClientService;
import com.harmoni.pos.order.config.MenuProperties;
import com.harmoni.pos.order.model.dto.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.Serializable;

/**
 * Service for retrieving user details from an external user management API.
 * <p>
 * This service uses a reactive HTTP client to call the user API, and deserializes
 * the JSON response into a {@link UserDto} object.
 * </p>
 */
@RequiredArgsConstructor
@Service("userService")
public class UserService implements Serializable {

    private final RestClientService restClientService;
    private final MenuProperties menuProperties;

    /**
     * Fetches user detail by username from the external service.
     *
     * @param username the username of the user to retrieve
     * @return the {@link UserDto} containing user details
     * @throws java.util.NoSuchElementException if the user response is null or cannot be parsed
     */
    public UserDto getUserDetail(String username) {
        String finalUrl = UriComponentsBuilder.fromHttpUrl(menuProperties.getUser().concat("/").concat(username))
                .toUriString();

        return restClientService.getData(username, finalUrl, new TypeReference<UserDto>() { })
                .blockOptional()
                .orElseThrow();
    }
}

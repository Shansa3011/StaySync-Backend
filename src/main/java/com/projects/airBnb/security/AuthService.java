package com.projects.airBnb.security;

import com.projects.airBnb.dto.LoginDTO;
import com.projects.airBnb.dto.SignUpRequestDTO;
import com.projects.airBnb.dto.UserDTO;
import com.projects.airBnb.entities.User;
import com.projects.airBnb.entities.enums.Role;
import com.projects.airBnb.exceptions.ResourceNotFoundException;
import com.projects.airBnb.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Set;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ModelMapper modelMapper;
    private final AuthenticationManager authenticationManager;
    private final JWTService  jwtService;

    public UserDTO signup(SignUpRequestDTO signUpRequestDTO){
        User user = userRepository.findByEmail(signUpRequestDTO.getEmail()).orElse(null);
        if(user != null){
            throw new RuntimeException("User already exists");
        }
        User newUser = modelMapper.map(signUpRequestDTO, User.class);
        newUser.setPassword(passwordEncoder.encode(signUpRequestDTO.getPassword()));
        newUser.setRoles(Set.of(Role.GUEST));
        newUser = userRepository.save(newUser);

        return modelMapper.map(newUser, UserDTO.class);
    }

    public String[] login(LoginDTO loginDTO){
         Authentication authentication =authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(
                loginDTO.getEmail(), loginDTO.getPassword()
        ));

         User user = (User) authentication.getPrincipal();

         String[] arr = new String[2];
         arr[0] =jwtService.generateAcessToken(user);
         arr[1] =jwtService.generateResponseToken(user);

         return arr;
    }


    public String refreshToken(String refreshToken){
        Long id = jwtService.getIdFromToken(refreshToken);
         User user = userRepository.findById(id).orElseThrow( () -> new ResourceNotFoundException("User not found with id: "+id));
         return jwtService.generateAcessToken(user);
    }

}

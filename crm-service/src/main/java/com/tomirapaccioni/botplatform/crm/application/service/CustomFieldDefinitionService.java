package com.tomirapaccioni.botplatform.crm.application.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.crm.application.dto.CustomFieldDefinitionRequest;
import com.tomirapaccioni.botplatform.crm.application.dto.CustomFieldDefinitionResponse;
import com.tomirapaccioni.botplatform.crm.domain.CustomFieldDefinition;
import com.tomirapaccioni.botplatform.crm.domain.CustomFieldScope;
import com.tomirapaccioni.botplatform.crm.domain.CustomFieldType;
import com.tomirapaccioni.botplatform.crm.infrastructure.persistence.CustomFieldDefinitionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomFieldDefinitionService {

    private static final Pattern FIELD_KEY_PATTERN = Pattern.compile("^[a-z][a-z0-9_]*$");
    private static final TypeReference<List<String>> LIST_STRING = new TypeReference<>() {};

    private final CustomFieldDefinitionRepository repository;
    private final ObjectMapper objectMapper;

    public List<CustomFieldDefinitionResponse> listByUserAndScope(Long userId, CustomFieldScope scope) {
        if (userId == null) return List.of();
        return repository.findByUserIdAndScopeOrderByPositionAsc(userId, scope)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public List<CustomFieldDefinitionResponse> listAllForUser(Long userId) {
        if (userId == null) return List.of();
        List<CustomFieldDefinitionResponse> contact = listByUserAndScope(userId, CustomFieldScope.CONTACT);
        List<CustomFieldDefinitionResponse> lead = listByUserAndScope(userId, CustomFieldScope.LEAD);
        return java.util.stream.Stream.concat(contact.stream(), lead.stream()).collect(Collectors.toList());
    }

    public Optional<CustomFieldDefinitionResponse> getByIdForUser(Long id, Long userId) {
        if (userId == null) return Optional.empty();
        return repository.findByIdAndUserId(id, userId).map(this::toResponse);
    }

    @Transactional
    public CustomFieldDefinitionResponse create(Long userId, CustomFieldDefinitionRequest request) {
        if (userId == null || request == null) {
            throw new IllegalArgumentException("userId y request son obligatorios");
        }
        validateFieldKey(request.getFieldKey());
        if (repository.existsByUserIdAndScopeAndFieldKey(userId, request.getScope(), request.getFieldKey())) {
            throw new IllegalArgumentException("Ya existe un campo con la clave '" + request.getFieldKey() + "' para este alcance");
        }
        if (request.getFieldType() == CustomFieldType.SELECT && (request.getOptions() == null || request.getOptions().isBlank())) {
            throw new IllegalArgumentException("Para tipo SELECT debe indicar options (JSON array)");
        }
        if (request.getFieldType() == CustomFieldType.SELECT) {
            validateOptionsJson(request.getOptions());
        }
        int position = request.getPosition() != null ? request.getPosition() : nextPosition(userId, request.getScope());
        CustomFieldDefinition def = CustomFieldDefinition.builder()
                .userId(userId)
                .scope(request.getScope())
                .fieldKey(request.getFieldKey().trim().toLowerCase())
                .label(request.getLabel().trim())
                .fieldType(request.getFieldType())
                .required(Boolean.TRUE.equals(request.getRequired()))
                .options(request.getOptions() != null ? request.getOptions().trim() : null)
                .position(position)
                .build();
        def = repository.save(def);
        log.info("Campo personalizado creado: id={} userId={} scope={} fieldKey={}", def.getId(), userId, request.getScope(), def.getFieldKey());
        return toResponse(def);
    }

    @Transactional
    public Optional<CustomFieldDefinitionResponse> update(Long id, Long userId, CustomFieldDefinitionRequest request) {
        if (userId == null || request == null) return Optional.empty();
        return repository.findByIdAndUserId(id, userId)
                .map(def -> {
                    if (request.getLabel() != null && !request.getLabel().isBlank()) def.setLabel(request.getLabel().trim());
                    if (request.getFieldType() != null) def.setFieldType(request.getFieldType());
                    if (request.getRequired() != null) def.setRequired(request.getRequired());
                    if (request.getOptions() != null) def.setOptions(request.getOptions().trim().isBlank() ? null : request.getOptions().trim());
                    if (request.getPosition() != null) def.setPosition(request.getPosition());
                    if (request.getFieldType() == CustomFieldType.SELECT && def.getOptions() != null) {
                        validateOptionsJson(def.getOptions());
                    }
                    return repository.save(def);
                })
                .map(this::toResponse);
    }

    @Transactional
    public boolean delete(Long id, Long userId) {
        if (userId == null) return false;
        if (!repository.existsById(id)) return false;
        Optional<CustomFieldDefinition> opt = repository.findByIdAndUserId(id, userId);
        if (opt.isEmpty()) return false;
        repository.delete(opt.get());
        log.info("Campo personalizado eliminado: id={} userId={}", id, userId);
        return true;
    }

    private int nextPosition(Long userId, CustomFieldScope scope) {
        List<CustomFieldDefinition> list = repository.findByUserIdAndScopeOrderByPositionAsc(userId, scope);
        return list.isEmpty() ? 0 : list.get(list.size() - 1).getPosition() + 1;
    }

    private void validateFieldKey(String fieldKey) {
        if (fieldKey == null || fieldKey.isBlank()) {
            throw new IllegalArgumentException("fieldKey es obligatorio");
        }
        String normalized = fieldKey.trim().toLowerCase();
        if (!FIELD_KEY_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("fieldKey debe ser minúsculas, empezar por letra y contener solo letras, números y guión bajo");
        }
    }

    private void validateOptionsJson(String options) {
        try {
            List<String> opts = objectMapper.readValue(options, LIST_STRING);
            if (opts == null || opts.isEmpty()) {
                throw new IllegalArgumentException("options debe ser un array JSON no vacío");
            }
        } catch (Exception e) {
            if (e instanceof IllegalArgumentException) throw (IllegalArgumentException) e;
            throw new IllegalArgumentException("options debe ser un JSON array de strings: " + e.getMessage());
        }
    }

    private CustomFieldDefinitionResponse toResponse(CustomFieldDefinition d) {
        return CustomFieldDefinitionResponse.builder()
                .id(d.getId())
                .userId(d.getUserId())
                .scope(d.getScope())
                .fieldKey(d.getFieldKey())
                .label(d.getLabel())
                .fieldType(d.getFieldType())
                .required(d.getRequired())
                .options(d.getOptions())
                .position(d.getPosition())
                .createdAt(d.getCreatedAt())
                .updatedAt(d.getUpdatedAt())
                .build();
    }
}

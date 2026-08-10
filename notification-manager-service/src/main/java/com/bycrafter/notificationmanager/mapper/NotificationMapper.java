package com.bycrafter.notificationmanager.mapper;

import com.bycrafter.notificationmanager.data.entity.NotificationLog;
import com.bycrafter.notificationmanager.service.dto.EventPayloadDTO;
import com.bycrafter.notificationmanager.service.dto.NotificationResponseDTO;
import com.bycrafter.notificationmanager.service.dto.NotificationServiceDTO;
import com.bycrafter.notificationmanager.util.NotificationBodyConverter;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(componentModel = "spring", uses = NotificationBodyConverter.class,
        injectionStrategy = InjectionStrategy.CONSTRUCTOR,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface NotificationMapper {

    NotificationServiceDTO toServiceDto(EventPayloadDTO eventPayloadDTO);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "errorMessage", ignore = true)
    @Mapping(target = "providerEventId", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    @Mapping(target = "body", source = "body")
    NotificationLog toEntity(NotificationServiceDTO notificationServiceDTO);

    NotificationResponseDTO toResponseDto(NotificationLog notificationLog);
}

package com.aed.aircraft.dto;

import java.util.List;

public record AuthorizeModelUserRequest(List<String> userIds) {
}

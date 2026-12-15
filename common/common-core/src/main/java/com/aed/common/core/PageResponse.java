package com.aed.common.core;

import java.util.List;

public record PageResponse<T>(long total, List<T> records) {
}

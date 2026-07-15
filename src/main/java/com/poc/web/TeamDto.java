package com.poc.web;

import java.util.List;

public record TeamDto(Long id, String name, List<String> players) {
}

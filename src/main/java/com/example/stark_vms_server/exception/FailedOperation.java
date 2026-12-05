package com.example.stark_vms_server.exception;

import java.util.Locale;

public final class FailedOperation {
    private static final String VEHICLES = "/api/vehicles";
    private static final String DOCUMENTS = "/api/documents";
    private static final String MAINTENANCE = "/api/maintenance";
    private static final String LOGIN = "/api/auth/login";
    private static final String ME = "/api/auth/me";
    private static final String HEALTH = "/api/health";

    private FailedOperation() {
    }

    public static String message(String method, String path, String reason) {
        String what = of(method, path);
        String why = reason == null ? "" : reason.strip();

        if (why.isEmpty()) {
            return what;
        }
        return what + " " + why;
    }

    public static String of(String method, String path) {
        String verb = method == null ? "" : method.toUpperCase(Locale.ROOT);
        String target = path == null ? "" : path;

        if (target.equals("/api/tracking") || target.startsWith("/api/tracking/")) {
            return "Live tracking request failed.";
        }

        boolean maintenance = target.startsWith(MAINTENANCE)
                || (target.startsWith(VEHICLES) && target.contains("/maintenance"));
        if (maintenance) {
            return switch (verb) {
                case "POST" -> "Maintenance creation failed.";
                case "PUT", "PATCH" -> "Maintenance update failed.";
                case "DELETE" -> "Maintenance deletion failed.";
                case "GET" -> "Maintenance could not be loaded.";
                default -> "Maintenance request failed.";
            };
        }
        boolean driver = target.startsWith("/api/drivers")
                || (target.startsWith(VEHICLES) && target.contains("/driver"));
        if (driver) {
            boolean assignment = target.startsWith(VEHICLES);
            return switch (verb) {
                case "POST" -> "Driver creation failed.";
                case "PUT" -> assignment ? "Driver assignment failed." : "Driver update failed.";
                case "PATCH" -> "Driver update failed.";
                case "DELETE" -> assignment ? "Driver unassignment failed." : "Driver deletion failed.";
                case "GET" -> "Driver data could not be loaded.";
                default -> "Driver request failed.";
            };
        }
        if (target.startsWith(DOCUMENTS) || (target.startsWith(VEHICLES) && target.contains("/documents"))) {
            return switch (verb) {
                case "POST" -> "Document submission failed.";
                case "PUT", "PATCH" -> "Document update failed.";
                case "DELETE" -> "Document deletion failed.";
                default -> "Documents could not be loaded.";
            };
        }
        if (target.startsWith(VEHICLES)) {
            boolean collection = target.equals(VEHICLES) || target.startsWith(VEHICLES + "?");
            return switch (verb) {
                case "POST" -> "Vehicle creation failed.";
                case "PUT", "PATCH" -> "Vehicle update failed.";
                case "DELETE" -> "Vehicle deletion failed.";
                case "GET" -> collection
                        ? "Vehicles could not be loaded."
                        : "Vehicle could not be loaded.";
                default -> "Vehicle request failed.";
            };
        }
        if (target.startsWith(LOGIN)) {
            return "Sign-in failed.";
        }
        if (target.startsWith(ME)) {
            return "Account could not be loaded.";
        }
        if (target.startsWith(HEALTH)) {
            return "Health check failed.";
        }
        return "Request failed.";
    }
}

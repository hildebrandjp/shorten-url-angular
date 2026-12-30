package com.shortener.shared;

public final class Routes {
    private static final String API = "/api/version1";
    public static final String SHORTEN = API + "/shorten";
    public static final String AUTH = API + "/auth";
    public static final String SIGNUP = AUTH + "/signup";
    public static final String LOGIN = AUTH + "/login";
    public static final String LOGOUT = AUTH + "/logout";
    public static final String SESSION = AUTH + "/session";
    public static final String CSRF = AUTH + "/csrf";

    private Routes() {}
}

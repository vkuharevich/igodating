package com.igodating.user.api;

public interface UserRoutes {

    String DEFAULT_URL = "http://user-service:9002";
    String ROOT = "/api";
    String USERS = ROOT + "/users";
    String USER_BY_ID = USERS + "/{id:\\d+}";
    String GENERATE_TOKEN = USERS + "/generateToken";
}

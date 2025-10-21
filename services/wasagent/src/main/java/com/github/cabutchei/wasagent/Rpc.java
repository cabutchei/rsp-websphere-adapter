package com.github.cabutchei.wasagent;



import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import com.fasterxml.jackson.databind.ObjectMapper;


class RpcIO {
    private final BufferedReader in; private final PrintWriter out;

    RpcIO(InputStream is, OutputStream os) {
        this.in = new BufferedReader(new InputStreamReader(is));
        this.out = new PrintWriter(new OutputStreamWriter(os), true);
    }
    Map<String,Object> readJson() throws IOException {
        String line = in.readLine(); if (line == null) return null;
        return parse(line);
    }
    void writeJson(Map<String,Object> obj) { out.println(stringify(obj)); }


    @SuppressWarnings("unchecked")
    static Map<String,Object> parse(String s) {
    // minimal JSON parser using java.util for MVP; replace with Jackson later
    // Only handles objects with strings/numbers/booleans and nested maps
    // For simplicity here, assume params are simple (the adapter controls them).
        try {
            return new ObjectMapper().readValue(s, Map.class);
        } catch (Throwable t) {
            throw new RuntimeException("Invalid JSON: "+s, t);
        }
    }
    
    static String stringify(Map<String,Object> m) {
        try {
            return new ObjectMapper().writeValueAsString(m);
        } catch (Exception e){
            throw new RuntimeException(e);
        }
    }
}


class RpcUtil {
    static Map<String,Object> ok(String id, Object result) { Map<String,Object> m=new HashMap<>(); m.put("id", id); m.put("result", result); return m; }
    static Map<String,Object> err(String id, int code, String msg) { Map<String,Object> m=new HashMap<>(); m.put("id", id); Map<String,Object> e=new HashMap<>(); e.put("code", code); e.put("message", msg); m.put("error", e); return m; }
    static Map<String,Object> event(String method, Map<String,Object> params){ Map<String,Object> m=new HashMap<>(); m.put("method", method); m.put("params", params); return m; }
}
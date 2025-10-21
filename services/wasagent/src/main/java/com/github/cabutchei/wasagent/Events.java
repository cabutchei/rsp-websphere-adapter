package com.github.cabutchei.wasagent;

class EventServer { public String state; public String message; public EventServer(){} public EventServer(String s,String m){state=s;message=m;} }
class EventApp    { public String appName; public String state; public String message; public EventApp(){} public EventApp(String a,String s,String m){appName=a;state=s;message=m;} }
class EventLog    { public String level; public String message; public EventLog(){} public EventLog(String l,String m){level=l;message=m;} }

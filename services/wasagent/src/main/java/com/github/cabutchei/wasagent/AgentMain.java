package com.github.cabutchei.wasagent;



public class AgentMain {
    public static void main(String[] args) throws Exception {
        RpcIO io = new RpcIO(System.in, System.out);
        new Agent(io).loop();
    }
}
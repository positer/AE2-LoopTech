package com.example.ae2hubprobe;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Properties;

/** Test-only IPC between distinct client JVMs; vanilla never reads these evidence files. */
final class CpuRestartQa {
    private static final String requested=System.getProperty("ae2hub.cpuRestart","");
    private static final String mode=requested.isBlank()?"direct":requested;
    static boolean checkpoint(){return mode.equals("checkpoint");}
    static boolean resume(){return mode.equals("resume");}
    static String scope(){return mode;}
    static void marker(Path evidence,String fixture,Properties facts)throws IOException{
        var target=evidence.resolve(fixture+"-restart.properties");
        try(var writer=Files.newBufferedWriter(target,StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW)){
            facts.store(writer,"AE2LpT CPU QA evidence; jobs themselves remain solely in the test world");
        }
    }
    static Properties read(String fixture)throws IOException{
        String root=System.getProperty("ae2hub.resumeFromEvidence");
        if(root==null)throw new IOException("Missing source evidence for restart verification");
        var marker=Path.of(root).toAbsolutePath().normalize().resolve(fixture+"-restart.properties");
        var facts=new Properties();
        try(var reader=Files.newBufferedReader(marker,StandardCharsets.UTF_8)){facts.load(reader);}
        return facts;
    }
    private CpuRestartQa(){}
}
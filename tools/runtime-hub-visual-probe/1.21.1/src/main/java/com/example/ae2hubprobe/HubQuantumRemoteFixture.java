package com.example.ae2hubprobe;

import java.nio.file.Path;
import net.minecraft.server.MinecraftServer;

/** Identical native Quantum lifecycle to HubQuantumFixture; differs only in the assembler's position.
 * Select exclusively (separate save/instance from the nearby fixture).
 */
public final class HubQuantumRemoteFixture {
    public static void start(MinecraftServer server,Path path){HubQuantumFixture.startRemote(server,path);}
    public static boolean finished(){return HubQuantumFixture.finished();}
}
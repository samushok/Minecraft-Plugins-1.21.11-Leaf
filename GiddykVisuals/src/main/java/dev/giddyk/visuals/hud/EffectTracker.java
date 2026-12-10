package dev.giddyk.visuals.hud;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
/** Tracks the maximum duration seen for each active effect. */
public final class EffectTracker {
 private final Map<String,Integer> max=new HashMap<>();
 private final Set<String> seen=new HashSet<>();
 public void beginFrame(){seen.clear();}
 public int update(String key,int ticksLeft){
  seen.add(key); if(ticksLeft<0)return -1;
  int m=max.getOrDefault(key,0); if(ticksLeft>m){m=ticksLeft;max.put(key,m);} return m;
 }
 public void endFrame(){max.keySet().removeIf(k->!seen.contains(k));}
}

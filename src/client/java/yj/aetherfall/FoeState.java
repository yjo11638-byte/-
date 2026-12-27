package yj.aetherfall;

/** Added to every entity render state: the boss it stands for, or null. */
public interface FoeState {
   Object aetherfall$foe();

   void aetherfall$foe(Object foe);
}
package fr.parissaclay.dkai.mining.lcm;

import fr.parissaclay.dkai.mining.core.Dataset;
import fr.parissaclay.dkai.mining.core.NaiveMiner;

import java.util.BitSet;

/**
 * Milestone 3 — closure operator: the closure of an itemset P in D, written
 * closure(P), is the intersection of all the transactions in cover(P). It
 * is the largest itemset having the same cover (and therefore the same
 * frequency) as P.
 */
public final class ClosureOperator {

    private ClosureOperator() {
    }

    public static BitSet closure(Dataset d, BitSet itemset) {
        // TODO Milestone 3: closure(P) = intersection of the transactions
        // in cover(P) (reuse NaiveMiner.cover), NOT their union -- common
        // pitfall, see the assignment sheet. Special case to handle: empty
        // cover(P) (convention: the closure is then the universe of items).
          BitSet cover = NaiveMiner.cover(d, itemset);
          if (cover.isEmpty()) {
              BitSet universe = new BitSet();
              universe.set(0,d.nbItems());
              return universe;

        }
          int startIndex= cover.nextSetBit(0);
          BitSet result= (BitSet) d.transaction(startIndex).clone();
          for (int i= cover.nextSetBit(startIndex+1);i>=0;i=cover.nextSetBit(i+1)){
              result.and(d.transaction(i));
          }
          return result;
    }

    /** An itemset is closed iff it is equal to its own closure. */
    public static boolean isClosed(Dataset d, BitSet itemset) {
        // TODO Milestone 3: can be expressed in one line from closure(...).
        return itemset.equals(closure(d,itemset));
    }
}

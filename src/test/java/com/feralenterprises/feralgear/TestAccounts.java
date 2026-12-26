package com.feralenterprises.feralgear;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import com.google.gson.Gson;
import com.google.inject.Guice;

final class TestAccounts
{
    static final Catalog DATA = new Catalog();
    static final Gson JSON = Guice.createInjector().getInstance(Gson.class);

    static int[] levels(int level)
    {
        int[] levels = new int[9];
        Arrays.fill(levels, level);
        levels[8] = Math.min(126, level + 20);
        return levels;
    }

    static Map<Integer, Integer> stock(int... ids)
    {
        Map<Integer, Integer> stock = new HashMap<>();
        for (int id : ids) stock.merge(id, 1, Integer::sum);
        return stock;
    }

    static Account player(int level, int... ids)
    {
        return new Account(levels(level), Set.of(), false, true, stock(ids), Map.of(), Map.of(), 1, true);
    }

    static final class Memory implements Session.Store
    {
        final Map<String, String> files = new HashMap<>();
        int writes;

        @Override public Profile read(String owner) throws IOException
        {
            return files.containsKey(owner) ? Profile.decode(JSON, owner, files.get(owner), DATA) : new Profile(owner);
        }

        @Override public void write(Profile profile)
        {
            writes++;
            files.put(profile.owner, profile.encode(JSON));
        }
    }
}

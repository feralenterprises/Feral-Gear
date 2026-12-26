package com.feralenterprises.feralgear;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardCopyOption;
import net.runelite.client.util.Filepath;

final class AccountStore implements Session.Store
{
    private static final int MAX_BYTES = 512 * 1024;
    private final Filepath directory;
    private final Gson gson;
    private final Catalog catalog;

    AccountStore(Filepath directory, Gson gson, Catalog catalog)
    {
        this.directory = directory;
        this.gson = gson;
        this.catalog = catalog;
    }

    private Filepath target(String owner) throws IOException
    {
        if (directory == null) throw new IOException("Storage unavailable");
        return directory.joinSegment("v1-" + owner + ".json");
    }

    @Override
    public Profile read(String owner) throws IOException
    {
        Filepath file = target(owner);
        if (!file.exists()) return new Profile(owner);
        if (file.size() > MAX_BYTES) throw new IOException("Oversized profile");
        try (Reader input = file.openReader())
        {
            StringBuilder text = new StringBuilder();
            char[] buffer = new char[4096];
            int count;
            while ((count = input.read(buffer)) >= 0)
            {
                text.append(buffer, 0, count);
                if (text.length() > MAX_BYTES) throw new IOException("Oversized profile");
            }
            return Profile.decode(gson, owner, text.toString(), catalog);
        }
    }

    @Override
    public void write(Profile profile) throws IOException
    {
        Filepath file = target(profile.owner);
        directory.createDirectories();
        Filepath temp = directory.createTempFile("gear-", ".tmp");
        try
        {
            try (Writer output = temp.openWriter())
            {
                output.write(profile.encode(gson));
            }
            // Never replace a readable save with one we would refuse at the next login.
            if (temp.size() > MAX_BYTES) throw new IOException("Oversized profile");
            try
            {
                temp.moveTo(file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            }
            catch (AtomicMoveNotSupportedException unsupported)
            {
                // Some network and synced folders. The temporary file is already complete.
                temp.moveTo(file, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        finally
        {
            temp.deleteIfExists();
        }
    }
}

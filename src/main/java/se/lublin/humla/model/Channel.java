/*
 * Copyright (C) 2014 Andrew Comminos
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package se.lublin.humla.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class Channel implements IChannel, Comparable<Channel> {
    private int mId;
    private int mPosition;
    private int mLevel;
    private boolean mTemporary;
    private Channel mParent;
    private String mName;
    private String mDescription;
    private byte[] mDescriptionHash;
    private List<Channel> mSubchannels;
    private List<User> mUsers;
    private List<User> mListeners;
    private List<Channel> mLinks;
    private int mPermissions;
    private boolean mIsEnterRestricted;
    private boolean mCanEnter = true;

    public Channel() {
        mSubchannels = new ArrayList<Channel>();
        mUsers = new ArrayList<User>();
        mListeners = new ArrayList<User>();
        mLinks = new ArrayList<Channel>();
    }

    public Channel(int id, boolean temporary) {
        this();
        mId = id;
        mTemporary = temporary;
    }

    /**
     * @see User#setChannel(Channel)
     */
    protected void addUser(User user) {
        if (user == null || mUsers.contains(user)) {
            return;
        }
        for (int i = 0; i < mUsers.size(); i++) {
            User u = mUsers.get(i);
            if (user.compareTo(u) <= 0) {
                mUsers.add(i, user);
                return;
            }
        }
        mUsers.add(user);
    }

    /**
     * @see User#setChannel(Channel)
     */
    protected void removeUser(User user) {
        mUsers.remove(user);
    }

    @Override
    public List<User> getUsers() {
        return Collections.unmodifiableList(mUsers);
    }

    public void addListener(User user) {
        if (user == null || mListeners.contains(user)) {
            return;
        }
        for (int i = 0; i < mListeners.size(); i++) {
            User u = mListeners.get(i);
            if (user.compareTo(u) <= 0) {
                mListeners.add(i, user);
                return;
            }
        }
        mListeners.add(user);
    }

    public void removeListener(User user) {
        mListeners.remove(user);
    }

    public void clearListeners() {
        mListeners.clear();
    }

    @Override
    public List<User> getListeners() {
        return Collections.unmodifiableList(mListeners);
    }

    @Override
    public int getId() {
        return mId;
    }

    public void setId(int mId) {
        this.mId = mId;
    }

    @Override
    public int getPosition() {
        return mPosition;
    }

    public void setPosition(int mPosition) {
        this.mPosition = mPosition;
    }

    @Override
    public boolean isTemporary() {
        return mTemporary;
    }

    public void setTemporary(boolean mTemporary) {
        this.mTemporary = mTemporary;
    }

    @Override
    public Channel getParent() {
        return mParent;
    }

    public void setParent(Channel mParent) {
        this.mParent = mParent;
    }

    @Override
    public String getName() {
        return mName;
    }

    public void setName(String mName) {
        this.mName = mName;
    }

    @Override
    public String getDescription() {
        return mDescription;
    }

    public void setDescription(String mDescription) {
        this.mDescription = mDescription;
    }

    @Override
    public byte[] getDescriptionHash() {
        return mDescriptionHash;
    }

    public void setDescriptionHash(byte[] mDescriptionHash) {
        this.mDescriptionHash = mDescriptionHash;
    }

    @Override
    public List<Channel> getSubchannels() {
        return Collections.unmodifiableList(mSubchannels);
    }

    public void addSubchannel(Channel channel) {
        if (channel == null || channel == this || mSubchannels.contains(channel)) {
            return;
        }
        for (int i = 0; i < mSubchannels.size(); i++) {
            Channel sc = mSubchannels.get(i);
            if (channel.compareTo(sc) <= 0) {
                mSubchannels.add(i, channel);
                return;
            }
        }
        mSubchannels.add(channel);
    }

    public void removeSubchannel(Channel channel) {
        mSubchannels.remove(channel);
    }

    @Override
    public List<Channel> getLinks() {
        return Collections.unmodifiableList(mLinks);
    }

    public void addLink(Channel channel) {
        if (channel == null || channel == this || mLinks.contains(channel)) {
            return;
        }
        for (int i = 0; i < mLinks.size(); i++) {
            Channel sc = mLinks.get(i);
            if (channel.compareTo(sc) <= 0) {
                mLinks.add(i, channel);
                return;
            }
        }
        mLinks.add(channel);
    }

    public void removeLink(Channel channel) {
        mLinks.remove(channel);
    }

    public void clearLinks() {
        mLinks.clear();
    }

    /**
     * Recursively fetches the subchannel user count.
     * FIXME: is it necessary to cache this?
     * @return The sum of users in this channel and its subchannel.
     */
    public int getSubchannelUserCount() {
        return getSubchannelUserCount(new HashSet<Channel>());
    }

    private int getSubchannelUserCount(Set<Channel> visited) {
        if (!visited.add(this)) {
            return 0;
        }
        int userCount = mUsers.size();
        for (Channel subc : mSubchannels) {
            if (subc != null) {
                userCount += subc.getSubchannelUserCount(visited);
            }
        }
        return userCount;
    }

    @Override
    public int getPermissions() {
        return mPermissions;
    }

    public void setPermissions(int permissions) {
        mPermissions = permissions;
    }

    @Override
    public boolean isEnterRestricted() {
        return mIsEnterRestricted;
    }

    public void setEnterRestricted(boolean isEnterRestricted) {
        mIsEnterRestricted = isEnterRestricted;
    }

    @Override
    public boolean canEnter() {
        return mCanEnter;
    }

    public void setCanEnter(boolean canEnter) {
        mCanEnter = canEnter;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        Channel channel = (Channel) o;

        if (mId != channel.mId) return false;

        return true;
    }

    @Override
    public int hashCode() {
        return mId;
    }

    @Override
    public int compareTo(Channel another) {
        if (another == null) {
            return 1;
        }
        if (mPosition != another.getPosition()) {
            return ((Integer) mPosition).compareTo(another.getPosition());
        }
        if (mName != null && another.getName() != null) {
            int nameCompare = mName.compareTo(another.getName());
            if (nameCompare != 0) {
                return nameCompare;
            }
        } else if (mName == null && another.getName() != null) {
            return -1;
        } else if (mName != null && another.getName() == null) {
            return 1;
        }
        return ((Integer) mId).compareTo(another.getId());
    }
}

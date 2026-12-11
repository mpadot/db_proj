package dataBaseEngine;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

//BST that maps a primary key to the byte offset of that row in the table file.
//I keep the tree in memory so searching is fast, then rewrite the .bst file whenever it changes.
public class BSTIndex {
    //Tiny type tags so I know how to read the key back off disk
    private static final byte KEY_INT = 1;
    private static final byte KEY_FLOAT = 2;
    private static final byte KEY_TEXT = 3;

    private static final class Node {
        Object key;
        long offset;
        Node left;
        Node right;

        Node(Object key, long offset) {
            this.key = key;
            this.offset = offset;
        }
    }

    private final File file;
    private Node root;

    //Opens (or creates) the .bst file and loads whatever was already saved
    public BSTIndex(File file) {
        this.file = file;
        this.root = null;
        if (file.exists() && file.length() > 0) {
            try {
                load();
            } catch (IOException exception) {
                throw new IllegalStateException("Could not load BST file: " + file.getPath(), exception);
            }
        }
    }

    //Adds a key -> offset pair. Spec says keys have to be unique so duplicates error out.
    public synchronized void insert(Object key, long offset) throws IOException {
        Object normalized = normalizeKey(key);
        if (findNode(root, normalized) != null) {
            throw new IllegalArgumentException("Duplicate primary key: " + key);
        }
        root = insertNode(root, normalized, offset);
        save();
    }

    //Returns the file offset for this key, or null if it's not in the tree
    public synchronized Long find(Object key) {
        Node node = findNode(root, normalizeKey(key));
        return node == null ? null : Long.valueOf(node.offset);
    }

    public synchronized boolean contains(Object key) {
        return find(key) != null;
    }

    public synchronized void delete(Object key) throws IOException {
        root = deleteNode(root, normalizeKey(key));
        save();
    }

    //Used if a row moves (we don't really move rows right now, but UPDATE might need it later)
    public synchronized void updateOffset(Object key, long newOffset) throws IOException {
        Node node = findNode(root, normalizeKey(key));
        if (node == null) {
            throw new IllegalArgumentException("Primary key not found: " + key);
        }
        node.offset = newOffset;
        save();
    }

    //Spec wants non-key searches on PK tables to walk the BST in order, so this gives those offsets
    public synchronized List<Long> inOrderOffsets() {
        List<Long> offsets = new ArrayList<>();
        inOrder(root, offsets);
        return offsets;
    }

    public synchronized void clear() throws IOException {
        root = null;
        save();
    }

    public File getFile() {
        return file;
    }

    private Node insertNode(Node node, Object key, long offset) {
        if (node == null) {
            return new Node(key, offset);
        }
        int cmp = compareKeys(key, node.key);
        if (cmp < 0) {
            node.left = insertNode(node.left, key, offset);
        } else if (cmp > 0) {
            node.right = insertNode(node.right, key, offset);
        }
        return node;
    }

    //Normal BST delete: 0 kids, 1 kid, or swap with in-order successor when there are 2
    private Node deleteNode(Node node, Object key) {
        if (node == null) {
            return null;
        }
        int cmp = compareKeys(key, node.key);
        if (cmp < 0) {
            node.left = deleteNode(node.left, key);
        } else if (cmp > 0) {
            node.right = deleteNode(node.right, key);
        } else {
            if (node.left == null) {
                return node.right;
            }
            if (node.right == null) {
                return node.left;
            }
            Node successor = minNode(node.right);
            node.key = successor.key;
            node.offset = successor.offset;
            node.right = deleteNode(node.right, successor.key);
        }
        return node;
    }

    private Node minNode(Node node) {
        while (node.left != null) {
            node = node.left;
        }
        return node;
    }

    private Node findNode(Node node, Object key) {
        while (node != null) {
            int cmp = compareKeys(key, node.key);
            if (cmp == 0) {
                return node;
            }
            node = cmp < 0 ? node.left : node.right;
        }
        return null;
    }

    private void inOrder(Node node, List<Long> offsets) {
        if (node == null) {
            return;
        }
        inOrder(node.left, offsets);
        offsets.add(Long.valueOf(node.offset));
        inOrder(node.right, offsets);
    }

    //Dumps the whole tree to the .bst file (preorder with a 0 marker for null)
    private void save() throws IOException {
        File parent = file.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        try (DataOutputStream out = new DataOutputStream(new FileOutputStream(file))) {
            writeNode(out, root);
            out.writeByte(0);
        }
    }

    private void writeNode(DataOutputStream out, Node node) throws IOException {
        if (node == null) {
            return;
        }
        out.writeByte(1);
        writeKey(out, node.key);
        out.writeLong(node.offset);
        writeNode(out, node.left);
        writeNode(out, node.right);
    }

    private void load() throws IOException {
        try (DataInputStream in = new DataInputStream(new FileInputStream(file))) {
            root = readNode(in);
        }
    }

    private Node readNode(DataInputStream in) throws IOException {
        int marker = in.read();
        if (marker <= 0) {
            return null;
        }
        Object key = readKey(in);
        long offset = in.readLong();
        Node node = new Node(key, offset);
        node.left = readNode(in);
        node.right = readNode(in);
        return node;
    }

    private void writeKey(DataOutputStream out, Object key) throws IOException {
        if (key instanceof Integer) {
            out.writeByte(KEY_INT);
            out.writeInt(((Integer) key).intValue());
        } else if (key instanceof Number) {
            out.writeByte(KEY_FLOAT);
            out.writeFloat(((Number) key).floatValue());
        } else {
            out.writeByte(KEY_TEXT);
            out.writeUTF(String.valueOf(key));
        }
    }

    private Object readKey(DataInputStream in) throws IOException {
        byte type = in.readByte();
        switch (type) {
            case KEY_INT:
                return Integer.valueOf(in.readInt());
            case KEY_FLOAT:
                return Float.valueOf(in.readFloat());
            case KEY_TEXT:
                return in.readUTF();
            default:
                throw new IOException("Unknown BST key type: " + type);
        }
    }

    //Parser sometimes gives Double/Long even when the column is int/float, so clean that up
    static Object normalizeKey(Object key) {
        if (key instanceof Double) {
            double value = ((Double) key).doubleValue();
            if (value == Math.rint(value) && value >= Integer.MIN_VALUE && value <= Integer.MAX_VALUE) {
                return Integer.valueOf((int) value);
            }
            return Float.valueOf((float) value);
        }
        if (key instanceof Float) {
            return key;
        }
        if (key instanceof Long) {
            return Integer.valueOf(((Long) key).intValue());
        }
        if (key instanceof Integer) {
            return key;
        }
        return String.valueOf(key);
    }

    //Numbers compare as doubles, text is case-insensitive (same idea as the rest of the project)
    static int compareKeys(Object left, Object right) {
        Object a = normalizeKey(left);
        Object b = normalizeKey(right);
        if (a instanceof Number && b instanceof Number) {
            return Double.compare(((Number) a).doubleValue(), ((Number) b).doubleValue());
        }
        return String.valueOf(a).compareToIgnoreCase(String.valueOf(b));
    }
}

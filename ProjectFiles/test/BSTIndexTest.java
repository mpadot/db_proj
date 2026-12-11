package test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.io.File;
import java.nio.file.Files;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import dataBaseEngine.BSTIndex;

//Quick check that insert/find/delete/in-order on the BST actually work
public class BSTIndexTest {

	private File file;
	private BSTIndex index;

	@Before
	public void setUp() throws Exception {
		file = new File("test-index.bst");
		Files.deleteIfExists(file.toPath());
		index = new BSTIndex(file);
	}

	@After
	public void tearDown() throws Exception {
		Files.deleteIfExists(file.toPath());
	}

	@Test
	public void insertFindDeleteAndInOrder() throws Exception {
		index.insert(Integer.valueOf(3), 30L);
		index.insert(Integer.valueOf(1), 10L);
		index.insert(Integer.valueOf(2), 20L);

		assertEquals(Long.valueOf(20L), index.find(Integer.valueOf(2)));
		List<Long> order = index.inOrderOffsets();
		assertEquals(List.of(Long.valueOf(10L), Long.valueOf(20L), Long.valueOf(30L)), order);

		index.delete(Integer.valueOf(1));
		assertNull(index.find(Integer.valueOf(1)));
		assertEquals(List.of(Long.valueOf(20L), Long.valueOf(30L)), index.inOrderOffsets());
	}
}

package com.urbansync.dao;

import com.urbansync.model.BaseEntity;
import com.urbansync.model.Complaint;
import com.urbansync.model.Incident;
import com.urbansync.model.Resource;
import com.urbansync.model.Road;
import com.urbansync.model.User;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.sql.Connection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests (no database) for the generic {@link EntityDao} contract. */
class EntityDaoTest {

    /** Each DAO must implement EntityDao with exactly its own entity type. */
    @Test
    void theFiveEntityDaosImplementTheContractWithTheirOwnEntityType() {
        Map<Class<?>, Class<?>> expected = Map.of(
                IncidentDao.class, Incident.class,
                ComplaintDao.class, Complaint.class,
                ResourceDao.class, Resource.class,
                RoadDao.class, Road.class,
                UserDao.class, User.class);
        expected.forEach((dao, entity) -> {
            assertTrue(EntityDao.class.isAssignableFrom(dao), dao.getSimpleName() + " implements EntityDao");
            assertEquals(entity, typeArgument(dao), dao.getSimpleName() + " is EntityDao<" + entity.getSimpleName() + ">");
            assertTrue(BaseEntity.class.isAssignableFrom(entity));
        });
    }

    /** The interface methods are the DAOs' existing public methods (no new or duplicated methods). */
    @Test
    void interfaceMethodsResolveToTheExistingDaoMethods() throws Exception {
        for (Class<?> dao : List.of(IncidentDao.class, ComplaintDao.class, ResourceDao.class, RoadDao.class, UserDao.class)) {
            Class<?> entity = typeArgument(dao);
            Method find = dao.getMethod("findById", Connection.class, long.class);
            Method insert = dao.getMethod("insert", Connection.class, entity);
            assertEquals(Optional.class, find.getReturnType());
            assertEquals(long.class, insert.getReturnType());
            assertSame(dao, find.getDeclaringClass());
            assertSame(dao, insert.getDeclaringClass());
        }
    }

    /** DAOs whose shape differs are deliberately not part of the contract. */
    @Test
    void daosWithADifferentShapeAreNotForcedIntoTheContract() {
        for (Class<?> dao : List.of(AlertDao.class, ZoneDao.class, SettingsDao.class, ActivityDao.class, ScenarioDao.class)) {
            assertFalse(EntityDao.class.isAssignableFrom(dao), dao.getSimpleName());
        }
    }

    /** Polymorphic, type-safe use through the interface (in-memory implementation, no SQL). */
    @Test
    void genericCodeWorksAgainstAnyEntityDao() throws Exception {
        EntityDao<Road> roads = new InMemoryDao<>();
        Road road = new Road();
        road.setName("Ring Road North");
        long id = roads.insert(null, road);
        assertEquals(1L, id);
        assertEquals(road, loadOrFail(roads, id));
        assertTrue(roads.findById(null, 99L).isEmpty());
    }

    private static <T extends BaseEntity> T loadOrFail(EntityDao<T> dao, long id) throws Exception {
        Optional<T> found = dao.findById(null, id);
        assertTrue(found.isPresent());
        return found.get();
    }

    private static Class<?> typeArgument(Class<?> dao) {
        for (Type t : dao.getGenericInterfaces()) {
            if (t instanceof ParameterizedType p && p.getRawType() == EntityDao.class) {
                Type arg = p.getActualTypeArguments()[0];
                assertNotNull(arg);
                return (Class<?>) arg;
            }
        }
        throw new AssertionError(dao.getSimpleName() + " does not declare EntityDao<...>");
    }

    /** Minimal in-memory EntityDao used only to exercise the contract. */
    private static final class InMemoryDao<T extends BaseEntity> implements EntityDao<T> {
        private final Map<Long, T> rows = new HashMap<>();
        private long nextId = 1;

        @Override
        public Optional<T> findById(Connection c, long id) {
            return Optional.ofNullable(rows.get(id));
        }

        @Override
        public long insert(Connection c, T entity) {
            long id = nextId++;
            rows.put(id, entity);
            return id;
        }
    }
}

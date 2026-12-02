package com.bakeby.bakebybackend.catalog.repository;

import com.bakeby.bakebybackend.catalog.entity.Store;
import com.bakeby.bakebybackend.common.persistence.BaseRepository;
import java.util.UUID;

public interface StoreRepository extends BaseRepository<Store, UUID> {}

package com.bakeby.bakebybackend.common.persistence;

import com.bakeby.bakebybackend.common.exception.ResourceNotFoundException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.NoRepositoryBean;

@NoRepositoryBean
public interface BaseRepository<T, ID> extends JpaRepository<T, ID> {

  default T getRequired(ID id, String name) {
    return findById(id).orElseThrow(() -> new ResourceNotFoundException(name, id));
  }
}

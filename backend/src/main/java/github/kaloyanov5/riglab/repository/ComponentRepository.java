package github.kaloyanov5.riglab.repository;

import github.kaloyanov5.riglab.entity.Component;
import github.kaloyanov5.riglab.entity.ComponentType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ComponentRepository extends JpaRepository<Component, Long>, JpaSpecificationExecutor<Component> {

    @Override
    @EntityGraph(Component.WITH_DETAILS)
    List<Component> findAll();

    @Override
    @EntityGraph(Component.WITH_DETAILS)
    List<Component> findAllById(Iterable<Long> ids);

    @Override
    @EntityGraph(Component.WITH_DETAILS)
    Page<Component> findAll(Specification<Component> spec, Pageable pageable);

    @Query("SELECT DISTINCT c.brand FROM Component c WHERE c.type = :type ORDER BY c.brand")
    List<String> findDistinctBrandsByType(ComponentType type);

    @Query("SELECT DISTINCT c.brand FROM Component c ORDER BY c.brand")
    List<String> findDistinctBrands();

    @EntityGraph(Component.WITH_DETAILS)
    List<Component> findByType(ComponentType type);

    @EntityGraph(Component.WITH_DETAILS)
    List<Component> findByNameContainingIgnoreCase(String name);
}

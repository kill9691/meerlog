package io.monitor.core.issue;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface IssueRepository extends JpaRepository<Issue, Long> {

    Optional<Issue> findByServiceNameAndFingerprint(String serviceName, String fingerprint);
}

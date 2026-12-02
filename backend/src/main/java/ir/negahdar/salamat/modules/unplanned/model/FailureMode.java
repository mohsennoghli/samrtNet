package ir.negahdar.salamat.modules.unplanned.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "failure_modes")
public class FailureMode {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "system_id", nullable = false)
    private FailureSystem system;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 300)
    private String name;

    @OneToMany(mappedBy = "mode", fetch = FetchType.LAZY)
    private List<FailureCause> causes = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public FailureSystem getSystem() { return system; }
    public void setSystem(FailureSystem system) { this.system = system; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public List<FailureCause> getCauses() { return causes; }
}

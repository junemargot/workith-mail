package com.workith.mail.domain.entity;

import com.workith.mail.domain.converter.StringListConverter;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "user_groups")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserGroup extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Convert(converter = StringListConverter.class)
    @Column(name = "members", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<String> members = new ArrayList<>(); // User IDs or email addresses

    // Helper methods
    public void addMember(String member) {
        if (!this.members.contains(member)) {
            this.members.add(member);
        }
    }

    public void removeMember(String member) {
        this.members.remove(member);
    }

    public boolean containsMember(String member) {
        return this.members.contains(member);
    }

    public int getMemberCount() {
        return this.members.size();
    }

    public boolean isEmpty() {
        return this.members.isEmpty();
    }
}
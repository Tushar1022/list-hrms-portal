//package com.grampanchayat.erp;
//
//import org.springframework.boot.SpringApplication;
//import org.springframework.boot.autoconfigure.SpringBootApplication;
//
//@SpringBootApplication
//public class GrampanchayatKusumbaApplication {
//
//	public static void main(String[] args) {
//		SpringApplication.run(GrampanchayatKusumbaApplication.class, args);
//	}
//
//}
package com.grampanchayat.erp;


import com.grampanchayat.erp.entity.ERole;
import com.grampanchayat.erp.entity.Role;
import com.grampanchayat.erp.entity.Village;
import com.grampanchayat.erp.repository.RoleRepository;
import com.grampanchayat.erp.repository.VillageRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class GramPanchayatErpApplication implements CommandLineRunner {

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private VillageRepository villageRepository;

    public static void main(String[] args) {
        SpringApplication.run(GramPanchayatErpApplication.class, args);
    }

    @Override
    public void run(String... args) throws Exception {
        // Initialize default roles
        initializeRoles();

        // Initialize sample village
        initializeSampleVillage();
    }

    private void initializeRoles() {
        if (roleRepository.count() == 0) {
            Role residentRole = new Role(ERole.ROLE_RESIDENT, "Village Resident - Can view notices, pay bills, raise complaints");
            Role officialRole = new Role(ERole.ROLE_OFFICIAL, "Gram Panchayat Official - Can create notices, generate bills, manage complaints");
            Role adminRole = new Role(ERole.ROLE_ADMIN, "System Administrator - Manages users, system configuration, and all records");

            roleRepository.save(residentRole);
            roleRepository.save(officialRole);
            roleRepository.save(adminRole);

            System.out.println("Default roles initialized successfully");
        }
    }

    private void initializeSampleVillage() {
        if (villageRepository.count() == 0) {
            Village village = new Village();
            village.setName("Sample Village");
            village.setCode("SV001");
            village.setDistrict("Sample District");
            village.setState("Sample State");
            village.setPincode("123456");
            village.setPopulation(5000);
            village.setGramPanchayatName("Sample Gram Panchayat");

            villageRepository.save(village);

            System.out.println("Sample village initialized successfully");
        }
    }
}

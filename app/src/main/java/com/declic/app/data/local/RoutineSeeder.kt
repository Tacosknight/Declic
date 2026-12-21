package com.declic.app.data.local

import com.declic.app.data.local.entity.EnergyLevel
import com.declic.app.data.local.entity.RoutinePeriod
import com.declic.app.data.local.entity.RoutineStepEntity
import com.declic.app.data.repository.RoutineRepository

object RoutineSeeder {

    suspend fun seedIfEmpty(routineRepository: RoutineRepository) {
        if (routineRepository.countSteps() > 0) return
        routineRepository.insertSteps(defaultSteps())
    }

    fun defaultSteps(): List<RoutineStepEntity> = listOf(
        // MATIN
        RoutineStepEntity(
            period = RoutinePeriod.MORNING,
            energyLevel = EnergyLevel.SURVIVAL,
            title = "Boire un grand verre d'eau",
            estimatedMinutes = 1,
            stepOrder = 0,
        ),
        RoutineStepEntity(
            period = RoutinePeriod.MORNING,
            energyLevel = EnergyLevel.SURVIVAL,
            title = "Prendre mon traitement",
            estimatedMinutes = 1,
            isMedicationReminder = true,
            reminderTime = "08:30",
            stepOrder = 1,
        ),
        RoutineStepEntity(
            period = RoutinePeriod.MORNING,
            energyLevel = EnergyLevel.SURVIVAL,
            title = "Me brosser les dents",
            estimatedMinutes = 2,
            stepOrder = 2,
        ),
        RoutineStepEntity(
            period = RoutinePeriod.MORNING,
            energyLevel = EnergyLevel.NORMAL,
            title = "Prendre une douche rapide",
            estimatedMinutes = 6,
            stepOrder = 3,
        ),
        RoutineStepEntity(
            period = RoutinePeriod.MORNING,
            energyLevel = EnergyLevel.NORMAL,
            title = "Prendre un petit-déjeuner simple",
            estimatedMinutes = 5,
            stepOrder = 4,
        ),
        RoutineStepEntity(
            period = RoutinePeriod.MORNING,
            energyLevel = EnergyLevel.FULL,
            title = "M'étirer ou prendre l'air 5 minutes",
            estimatedMinutes = 5,
            stepOrder = 5,
        ),
        RoutineStepEntity(
            period = RoutinePeriod.MORNING,
            energyLevel = EnergyLevel.FULL,
            title = "Choisir mes 3 priorités du jour",
            estimatedMinutes = 5,
            stepOrder = 6,
        ),
        RoutineStepEntity(
            period = RoutinePeriod.MORNING,
            energyLevel = EnergyLevel.FULL,
            title = "Aérer la pièce et faire le lit",
            estimatedMinutes = 5,
            stepOrder = 7,
        ),

        // SOIR
        RoutineStepEntity(
            period = RoutinePeriod.EVENING,
            energyLevel = EnergyLevel.SURVIVAL,
            title = "Prendre mon traitement du soir",
            estimatedMinutes = 1,
            isMedicationReminder = true,
            reminderTime = "21:00",
            stepOrder = 0,
        ),
        RoutineStepEntity(
            period = RoutinePeriod.EVENING,
            energyLevel = EnergyLevel.SURVIVAL,
            title = "Me brosser les dents",
            estimatedMinutes = 2,
            stepOrder = 1,
        ),
        RoutineStepEntity(
            period = RoutinePeriod.EVENING,
            energyLevel = EnergyLevel.SURVIVAL,
            title = "Poser mon téléphone en charge loin du lit",
            estimatedMinutes = 1,
            stepOrder = 2,
        ),
        RoutineStepEntity(
            period = RoutinePeriod.EVENING,
            energyLevel = EnergyLevel.NORMAL,
            title = "Préparer mes vêtements pour demain",
            estimatedMinutes = 3,
            stepOrder = 3,
        ),
        RoutineStepEntity(
            period = RoutinePeriod.EVENING,
            energyLevel = EnergyLevel.NORMAL,
            title = "Tamiser les lumières",
            estimatedMinutes = 2,
            stepOrder = 4,
        ),
        RoutineStepEntity(
            period = RoutinePeriod.EVENING,
            energyLevel = EnergyLevel.FULL,
            title = "Ranger 5 minutes le salon ou le bureau",
            estimatedMinutes = 5,
            stepOrder = 5,
        ),
        RoutineStepEntity(
            period = RoutinePeriod.EVENING,
            energyLevel = EnergyLevel.FULL,
            title = "Lire quelques pages ou écouter un son calme",
            estimatedMinutes = 10,
            stepOrder = 6,
        ),

        // DÉPART
        RoutineStepEntity(
            period = RoutinePeriod.DEPARTURE,
            energyLevel = EnergyLevel.SURVIVAL,
            title = "Vérifier le trio vital : clés, téléphone, portefeuille",
            estimatedMinutes = 1,
            stepOrder = 0,
        ),
        RoutineStepEntity(
            period = RoutinePeriod.DEPARTURE,
            energyLevel = EnergyLevel.SURVIVAL,
            title = "Mettre mes chaussures et prendre mon sac",
            estimatedMinutes = 2,
            stepOrder = 1,
        ),
        RoutineStepEntity(
            period = RoutinePeriod.DEPARTURE,
            energyLevel = EnergyLevel.NORMAL,
            title = "Prendre ma gourde et mon chargeur",
            estimatedMinutes = 2,
            stepOrder = 2,
        ),
        RoutineStepEntity(
            period = RoutinePeriod.DEPARTURE,
            energyLevel = EnergyLevel.NORMAL,
            title = "Vérifier lumières, fenêtres et plaques",
            estimatedMinutes = 2,
            stepOrder = 3,
        ),
        RoutineStepEntity(
            period = RoutinePeriod.DEPARTURE,
            energyLevel = EnergyLevel.FULL,
            title = "Glisser une collation et mes écouteurs",
            estimatedMinutes = 2,
            stepOrder = 4,
        ),
    )
}
